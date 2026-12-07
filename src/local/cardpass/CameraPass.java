package local.cardpass;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** One live rear-camera session; each shutter waits for durable batch acknowledgement. */
final class CameraPass extends FrameLayout {
    private final MainActivity owner;
    private final String side;
    private final TextureView preview;
    private final FrameLayout previewBox;
    private final TextView count, status;
    private final Button shutter, done, zoomOut, zoomIn, zoomReset;
    private final SeekBar zoomSlider;
    private CameraZoom zoomControl;
    private float zoom = 1;
    private boolean zoomChanging;
    private int zoomGeneration;
    private String cameraId;
    private volatile CaptureRequest lastPreviewRequest, lastPhotoRequest; // Submitted camera metadata for diagnostics.
    private final Runnable zoomTimeout = () -> fail("Zoom could not settle. Tap Done and reopen this pass.");
    private final HandlerThread thread = new HandlerThread("CardPass-live-camera");
    private final Handler io;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private Surface previewSurface;
    private Size previewSize;
    private int sensorRotation, afMode;
    private volatile boolean closed;
    private boolean opening, ready, busy, finishAfterSave;
    private volatile String activeFile;
    private final Runnable timeout = () -> fail("Camera did not return a photo. Tap capture to retry.");

    CameraPass(MainActivity activity, String side, int saved) {
        super(activity); owner=activity; this.side=side;
        setBackgroundColor(0xff101725); setClickable(true); setFocusable(true);
        thread.start(); io=new Handler(thread.getLooper());
        LinearLayout layout=new LinearLayout(activity); layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20),dp(12),dp(20),dp(16)); addView(layout,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(activity); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(side.equals("front")?"Front pass":"Back pass",24,0xffffffff);title.setTypeface(null,1);
        header.addView(title,new LinearLayout.LayoutParams(0,dp(56),1));
        done=control("Done",0xff334ecc,0xffffffff);header.addView(done,new LinearLayout.LayoutParams(dp(92),dp(52)));
        layout.addView(header);
        count=text("",18,0xffffffff);count.setPadding(0,dp(8),0,dp(10));layout.addView(count);
        previewBox=new FrameLayout(activity);previewBox.setBackgroundColor(0xff000000);
        preview=new TextureView(activity);preview.setContentDescription("Live rear camera preview");
        previewBox.addView(preview,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        layout.addView(previewBox,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout zoomRow=new LinearLayout(activity);zoomRow.setGravity(Gravity.CENTER_VERTICAL);zoomRow.setPadding(0,dp(6),0,0);
        zoomOut=control("−",0xff22304a,0xffffffff);zoomOut.setContentDescription("Zoom out");zoomRow.addView(zoomOut,new LinearLayout.LayoutParams(dp(48),dp(48)));
        zoomSlider=new SeekBar(activity);zoomSlider.setMax(1000);zoomSlider.setContentDescription("Camera zoom");zoomSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff5d56a));zoomSlider.setProgressTintList(android.content.res.ColorStateList.valueOf(0xfff5d56a));zoomRow.addView(zoomSlider,new LinearLayout.LayoutParams(0,dp(48),1));
        zoomReset=control("1.0×",0xff22304a,0xffffffff);zoomReset.setTextSize(16);zoomReset.setContentDescription("Reset zoom to 1 times");zoomRow.addView(zoomReset,new LinearLayout.LayoutParams(dp(70),dp(48)));
        zoomIn=control("+",0xff22304a,0xffffffff);zoomIn.setContentDescription("Zoom in");LinearLayout.LayoutParams plus=new LinearLayout.LayoutParams(dp(48),dp(48));plus.leftMargin=dp(6);zoomRow.addView(zoomIn,plus);layout.addView(zoomRow);
        zoomOut.setOnClickListener(v->setZoom(zoom/1.2f));zoomIn.setOnClickListener(v->setZoom(zoom*1.2f));zoomReset.setOnClickListener(v->setZoom(1));
        zoomSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(user&&zoomControl!=null)setZoom(zoomControl.fromProgress(p));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        status=text("Opening camera…",16,0xffd9e1f5);status.setGravity(Gravity.CENTER);status.setMinHeight(dp(48));layout.addView(status);
        shutter=control("Capture "+side,0xfff5d56a,0xff332900);shutter.setEnabled(false);
        layout.addView(shutter,new LinearLayout.LayoutParams(-1,dp(72)));
        TextView hint=text("Keep feeding cards. Tap Done when this pass is finished.",14,0xffd9e1f5);hint.setGravity(Gravity.CENTER);hint.setPadding(0,dp(12),0,0);layout.addView(hint);
        done.setOnClickListener(v->{ if(busy){finishAfterSave=true;done.setEnabled(false);status.setText("Finishing the current photo…");}else owner.closeCameraPass(); });
        shutter.setOnClickListener(v->{if(!busy&&ready)owner.takePassPhoto();});
        previewBox.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fitPreview());
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
            public void onSurfaceTextureAvailable(SurfaceTexture texture,int width,int height){open();}
            public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int width,int height){transform();}
            public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){return true;}
            public void onSurfaceTextureUpdated(SurfaceTexture texture){}
        });
        if(Build.VERSION.SDK_INT>=35)setOnApplyWindowInsetsListener((v,insets)->{Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());setPadding(safe.left,safe.top,safe.right,safe.bottom);return WindowInsets.CONSUMED;});
        saved(saved);
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int sp,int color){TextView view=new TextView(owner);view.setText(value);view.setTextSize(sp);view.setTextColor(color);return view;}
    private Button control(String label,int fill,int ink){Button b=new Button(owner);b.setText(label);b.setContentDescription(label);b.setTextSize(18);b.setAllCaps(false);b.setTextColor(ink);GradientDrawable shape=new GradientDrawable();shape.setColor(fill);shape.setCornerRadius(dp(14));b.setBackground(shape);return b;}
    void saved(int total){busy=false;activeFile=null;removeCallbacks(timeout);count.setText(total+" "+(side.equals("front")?"fronts":"backs")+" saved");status.setText(ready?"Ready for "+side+" "+(total+1):"Opening camera…");shutter.setEnabled(ready&&!zoomChanging);updateZoomControls();if(finishAfterSave)owner.closeCameraPass();}
    void saving(){busy=true;shutter.setEnabled(false);updateZoomControls();status.setText("Saving photo…");}
    void failure(String message){busy=false;activeFile=null;removeCallbacks(timeout);status.setText(message);shutter.setEnabled(ready&&!zoomChanging);updateZoomControls();done.setEnabled(true);if(finishAfterSave)owner.closeCameraPass();}
    boolean isBusy(){return busy||zoomChanging;}

    private void open(){
        if(closed||opening)return;opening=true;
        try{
            CameraManager manager=owner.getSystemService(CameraManager.class);String selected=null;CameraCharacteristics info=null;
            for(String id:manager.getCameraIdList()){CameraCharacteristics c=manager.getCameraCharacteristics(id);Integer facing=c.get(CameraCharacteristics.LENS_FACING);if(facing!=null&&facing==CameraCharacteristics.LENS_FACING_BACK){selected=id;info=c;break;}}
            if(selected==null)throw new IOException("No rear camera is available.");
            cameraId=selected;zoomControl=new CameraZoom(info);zoom=zoomControl.clamp(owner.getPreferences(0).getFloat("zoom_"+cameraId,1));updateZoomControls();
            sensorRotation=info.get(CameraCharacteristics.SENSOR_ORIENTATION);
            afMode=CaptureRequest.CONTROL_AF_MODE_OFF;for(int mode:info.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES))if(mode==CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)afMode=mode;
            StreamConfigurationMap map=info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size jpeg=null;for(Size size:map.getOutputSizes(ImageFormat.JPEG)){long pixels=(long)size.getWidth()*size.getHeight();if(Math.min(size.getWidth(),size.getHeight())>=750&&pixels<=16000000&&(jpeg==null||pixels>(long)jpeg.getWidth()*jpeg.getHeight()))jpeg=size;}
            if(jpeg==null)throw new IOException("Camera has no supported photo size.");
            double ratio=(double)jpeg.getWidth()/jpeg.getHeight();double best=Double.MAX_VALUE;
            for(Size size:map.getOutputSizes(SurfaceTexture.class)){if(size.getWidth()>1920||size.getHeight()>1920)continue;double score=Math.abs((double)size.getWidth()/size.getHeight()-ratio)*10000+Math.abs(size.getWidth()-1280);if(score<best){best=score;previewSize=size;}}
            if(previewSize==null)throw new IOException("Camera preview size unavailable.");
            reader=ImageReader.newInstance(jpeg.getWidth(),jpeg.getHeight(),ImageFormat.JPEG,2);
            reader.setOnImageAvailableListener(this::photoAvailable,io);
            fitPreview();
            manager.openCamera(selected,new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice device){if(closed){device.close();return;}camera=device;configure();}
                public void onDisconnected(CameraDevice device){device.close();post(()->fail("Camera disconnected. Tap Done and reopen this pass."));}
                public void onError(CameraDevice device,int code){device.close();post(()->fail("Camera unavailable. Tap Done and reopen this pass."));}
            },new Handler(Looper.getMainLooper()));
        }catch(Exception error){fail("Could not open the camera: "+error.getMessage());}
    }
    private void configure(){
        try{
            SurfaceTexture texture=preview.getSurfaceTexture();if(texture==null||closed)return;texture.setDefaultBufferSize(previewSize.getWidth(),previewSize.getHeight());previewSurface=new Surface(texture);
            camera.createCaptureSession(Arrays.asList(previewSurface,reader.getSurface()),new CameraCaptureSession.StateCallback(){
                public void onConfigured(CameraCaptureSession configured){if(closed){configured.close();return;}session=configured;post(()->{if(!closed){ready=true;applyPreviewZoom();}});}
                public void onConfigureFailed(CameraCaptureSession configured){post(()->fail("Camera configuration failed. Tap Done and reopen this pass."));}
            },io);
        }catch(Exception error){post(()->fail("Could not start preview. Tap Done and reopen this pass."));}
    }
    private void updateZoomControls(){
        boolean enabled=ready&&!busy&&!closed&&zoomControl!=null&&zoomControl.max>zoomControl.min;
        zoomSlider.setEnabled(enabled);zoomReset.setEnabled(enabled);zoomOut.setEnabled(enabled&&zoom>zoomControl.min+0.0001f);zoomIn.setEnabled(enabled&&zoom<zoomControl.max-0.0001f);
        for(View view:new View[]{zoomOut,zoomIn,zoomReset,zoomSlider})view.setAlpha(view.isEnabled()?1f:0.45f);
        zoomReset.setText(String.format(Locale.US,"%.1f×",zoom));zoomReset.setContentDescription(String.format(Locale.US,"Zoom %.1f times. Reset zoom to 1 times",zoom));
        if(zoomControl!=null)zoomSlider.setProgress(zoomControl.progress(zoom));
    }
    private void setZoom(float value){
        if(closed||busy||!ready||zoomControl==null)return;
        float next=zoomControl.clamp(value);if(Math.abs(next-zoom)<0.00001f)return;
        zoom=next;
        // Remember the user's selection even if Done closes before its first preview frame.
        owner.getPreferences(0).edit().putFloat("zoom_"+cameraId,zoom).apply();
        applyPreviewZoom();
    }
    private void applyPreviewZoom(){
        if(closed||session==null)return;
        final float requestedZoom=zoom;final int generation=++zoomGeneration;
        zoomChanging=true;shutter.setEnabled(false);updateZoomControls();removeCallbacks(zoomTimeout);postDelayed(zoomTimeout,5000);
        io.post(()->{try{
            if(closed)return;
            CaptureRequest.Builder request=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);request.addTarget(previewSurface);settings(request,requestedZoom);
            lastPreviewRequest=request.build();
            session.setRepeatingRequest(lastPreviewRequest,new CameraCaptureSession.CaptureCallback(){
                private boolean observed;
                public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult result){if(observed)return;observed=true;post(()->{if(closed||!ready||generation!=zoomGeneration)return;removeCallbacks(zoomTimeout);zoomChanging=false;owner.getPreferences(0).edit().putFloat("zoom_"+cameraId,requestedZoom).apply();updateZoomControls();shutter.setEnabled(ready&&!busy);if(!busy)status.setText("Ready — capture each card, then slide the next one in.");});}
            },io);
        }catch(Exception error){post(()->{if(generation==zoomGeneration)fail("Could not apply zoom. Tap Done and reopen this pass.");});}});
    }
    private void settings(CaptureRequest.Builder request,float ratio){zoomControl.apply(request,ratio);request.set(CaptureRequest.CONTROL_MODE,CaptureRequest.CONTROL_MODE_AUTO);request.set(CaptureRequest.CONTROL_AF_MODE,afMode);request.set(CaptureRequest.CONTROL_AE_MODE,CaptureRequest.CONTROL_AE_MODE_ON);request.set(CaptureRequest.FLASH_MODE,CaptureRequest.FLASH_MODE_OFF);request.set(CaptureRequest.CONTROL_EFFECT_MODE,CaptureRequest.CONTROL_EFFECT_MODE_OFF);}
    void capture(String name){
        saving();activeFile=name;final float capturedZoom=zoom;postDelayed(timeout,15000);
        io.post(()->{try{
            if(closed||session==null||camera==null)throw new IOException("Camera is closed");
            CaptureRequest.Builder request=camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);request.addTarget(reader.getSurface());settings(request,capturedZoom);request.set(CaptureRequest.JPEG_QUALITY,(byte)95);
            int degrees=owner.getWindowManager().getDefaultDisplay().getRotation()*90;
            request.set(CaptureRequest.JPEG_ORIENTATION,(sensorRotation-degrees+360)%360);
            lastPhotoRequest=request.build();
            session.capture(lastPhotoRequest,new CameraCaptureSession.CaptureCallback(){public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure f){post(()->fail("Photo could not be captured. Try again."));}},io);
        }catch(Exception error){post(()->fail("Photo could not be captured. Try again."));}});
    }
    private void photoAvailable(ImageReader source){
        String name=activeFile;File temporary=null;
        try(Image image=source.acquireNextImage()){
            if(image==null||name==null||closed)return;
            ByteBuffer bytes=image.getPlanes()[0].getBuffer();int size=bytes.remaining();File folder=new File(owner.getFilesDir(),"captures");folder.mkdirs();
            if(size<=0||size>CaptureJob.MAX_BYTES||folder.getUsableSpace()<size+CaptureJob.RESERVE_BYTES)throw new IOException("Not enough storage or photo exceeds 64 MB.");
            temporary=new File(folder,name+".camera");File target=new File(folder,name);
            try(FileOutputStream output=new FileOutputStream(temporary)){byte[] chunk=new byte[65536];while(bytes.hasRemaining()){int n=Math.min(bytes.remaining(),chunk.length);bytes.get(chunk,0,n);output.write(chunk,0,n);}output.getFD().sync();}
            if(!temporary.renameTo(target))throw new IOException("Could not finish the photo file.");
            post(()->{removeCallbacks(timeout);owner.passPhotoReady(name);});
        }catch(Exception|OutOfMemoryError error){post(()->fail("Could not save photo. No position changed. "+error.getMessage()));}
        finally{if(temporary!=null&&temporary.exists())temporary.delete();}
    }
    private void fail(String message){if(closed)return;ready=false;removeCallbacks(timeout);removeCallbacks(zoomTimeout);owner.passPhotoFailed(activeFile,message+" Tap Done and reopen the pass.");}
    private void fitPreview(){
        if(previewSize==null||previewBox.getWidth()==0||previewBox.getHeight()==0)return;
        int rotation=(sensorRotation-owner.getWindowManager().getDefaultDisplay().getRotation()*90+360)%360;
        double ratio=rotation%180==0?(double)previewSize.getWidth()/previewSize.getHeight():(double)previewSize.getHeight()/previewSize.getWidth();
        int w=previewBox.getWidth(),h=(int)Math.round(w/ratio);if(h>previewBox.getHeight()){h=previewBox.getHeight();w=(int)Math.round(h*ratio);}
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(w,h,Gravity.CENTER);preview.setLayoutParams(p);transform();
    }
    private void transform(){
        if(previewSize==null||preview.getWidth()==0)return;
        // TextureView applies the sensor transform; compensate display rotation and preserve aspect via fitted view bounds.
        int rotation=owner.getWindowManager().getDefaultDisplay().getRotation();Matrix matrix=new Matrix();float cx=preview.getWidth()/2f,cy=preview.getHeight()/2f;
        if(rotation==Surface.ROTATION_90||rotation==Surface.ROTATION_270){RectF view=new RectF(0,0,preview.getWidth(),preview.getHeight());RectF buffer=new RectF(0,0,previewSize.getHeight(),previewSize.getWidth());buffer.offset(cx-buffer.centerX(),cy-buffer.centerY());matrix.setRectToRect(view,buffer,Matrix.ScaleToFit.FILL);float scale=Math.max((float)preview.getHeight()/previewSize.getHeight(),(float)preview.getWidth()/previewSize.getWidth());matrix.postScale(scale,scale,cx,cy);matrix.postRotate(90*(rotation-2),cx,cy);}else if(rotation==Surface.ROTATION_180)matrix.postRotate(180,cx,cy);
        preview.setTransform(matrix);
    }
    void shutdown(){
        closed=true;removeCallbacks(timeout);removeCallbacks(zoomTimeout);ready=false;
        io.post(()->{if(session!=null)session.close();if(camera!=null)camera.close();if(reader!=null)reader.close();if(previewSurface!=null)previewSurface.release();thread.quitSafely();owner.runOnUiThread(owner::passCameraStopped);});
    }
}
