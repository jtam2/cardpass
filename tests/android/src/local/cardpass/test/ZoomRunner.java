package local.cardpass.test;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Rect;
import android.hardware.camera2.*;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;
import java.io.File;
import java.lang.reflect.*;
import org.json.*;

/** Real camera journey plus explicit request-metadata and controlled crop fallback checks. */
public class ZoomRunner extends ContinuousRecoveryRunner {
    Object field(Object object,String name)throws Exception {Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
    float ratio()throws Exception{return (Float)field(pass(),"zoom");}
    void choose(float value)throws Exception {Object p=pass();Method m=p.getClass().getDeclaredMethod("setZoom",float.class);m.setAccessible(true);runOnMainSync(()->{try{m.invoke(p,value);}catch(Exception e){throw new RuntimeException(e);}});waitReady();}
    void matchRequests(float expected)throws Exception {
        Object p=pass();CaptureRequest preview=(CaptureRequest)field(p,"lastPreviewRequest"),photo=(CaptureRequest)field(p,"lastPhotoRequest");
        if((Boolean)field(field(p,"zoomControl"),"ratioControl")) {
            ok(Math.abs(preview.get(CaptureRequest.CONTROL_ZOOM_RATIO)-expected)<0.001,"Submitted preview uses selected ratio");
            ok(Math.abs(photo.get(CaptureRequest.CONTROL_ZOOM_RATIO)-expected)<0.001,"Submitted JPEG uses the same selected ratio");
        }else ok(preview.get(CaptureRequest.SCALER_CROP_REGION).equals(photo.get(CaptureRequest.SCALER_CROP_REGION)),"Submitted preview and JPEG use matching sensor crops");
        ok(photo.get(CaptureRequest.CONTROL_EFFECT_MODE)==CaptureRequest.CONTROL_EFFECT_MODE_OFF,"Zoom does not enable an image effect");
    }
    void layout()throws Exception {
        Object p=pass();int width=getTargetContext().getResources().getDisplayMetrics().widthPixels,height=getTargetContext().getResources().getDisplayMetrics().heightPixels;
        float density=getTargetContext().getResources().getDisplayMetrics().density;
        for(String n:new String[]{"zoomOut","zoomIn","zoomReset","zoomSlider","shutter","done"}){
            View v=(View)field(p,n);int[] xy=new int[2];v.getLocationOnScreen(xy);
            ok(v.getWidth()/density>=44&&v.getHeight()/density>=44,"Touch target at least44dp: "+n);
            ok(xy[0]>=0&&xy[1]>=0&&xy[0]+v.getWidth()<=width&&xy[1]+v.getHeight()<=height,"Control fits screen: "+n);
        }
        ok(((View)field(p,"previewBox")).getHeight()/density>=100,"Live preview retains usable height");
    }
    public void onStart(){Bundle result=new Bundle();try{
        files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();getUiAutomation();empty();open();
        if("remembered".equals(phase)){CameraManager manager=getTargetContext().getSystemService(CameraManager.class);for(String id:manager.getCameraIdList()){Integer facing=manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);if(facing!=null&&facing==CameraCharacteristics.LENS_FACING_BACK){ok(activity.getPreferences(0).edit().putFloat("zoom_"+id,Float.MAX_VALUE).commit(),"Seed remembered zoom beyond supported camera range");break;}}}
        click("Capture next front");waitReady();
        Object front=pass(),control=field(front,"zoomControl");
        if("fallback".equals(phase)){
            Field flag=control.getClass().getDeclaredField("ratioControl");flag.setAccessible(true);flag.setBoolean(control,false);
            Field minimum=control.getClass().getDeclaredField("min");minimum.setAccessible(true);minimum.setFloat(control,1);
            CameraManager manager=getTargetContext().getSystemService(CameraManager.class);Float digital=manager.getCameraCharacteristics((String)field(front,"cameraId")).get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);Field maximum=control.getClass().getDeclaredField("max");maximum.setAccessible(true);maximum.setFloat(control,digital==null?1:Math.max(1,digital));
            Method apply=front.getClass().getDeclaredMethod("applyPreviewZoom");apply.setAccessible(true);runOnMainSync(()->{try{apply.invoke(front);}catch(Exception e){throw new RuntimeException(e);}});waitReady();note("Controlled fallback: real API35 camera using crop-region requests, not an API26 device test");
        }
        float min=(Float)field(control,"min"),max=(Float)field(control,"max");note("Reported zoom range "+min+".."+max+" ratioAPI="+field(control,"ratioControl"));
        ok(min>0&&min<=1&&max>=1,"Reported zoom range includes1x");
        if("immediate-done".equals(phase)){
            choose(1);float selected=Math.min(2,max);Method change=front.getClass().getDeclaredMethod("setZoom",float.class);change.setAccessible(true);
            boolean[] unsettled={false},exited={false};
            // One UI turn prevents the preview completion callback from running before Done.
            runOnMainSync(()->{try{change.invoke(front,selected);unsettled[0]=(Boolean)field(front,"zoomChanging");exited[0]=((View)field(front,"done")).performClick();}catch(Exception e){throw new RuntimeException(e);}});
            ok(unsettled[0],"Done pressed before selected zoom preview callback");ok(exited[0],"Actual Done button exits during zoom change");Thread.sleep(700);ok(pass()==null,"Immediate Done releases camera pass");
            contains("Fronts (0)");click("Backs (0)");click("Capture next back");waitReady();ok(Math.abs(ratio()-selected)<0.001,"Back pass retains selection made immediately before Done");
            capture("back",1);matchRequests(selected);ok(nativeButton("Done"),"Exit back pass after retained-zoom photo");result.putString("result","PASS "+checks);return;
        }
        if("remembered".equals(phase)){
            ok(Math.abs(ratio()-max)<0.001,"Reopening clamps remembered ratio to reported maximum");ok(((android.widget.Button)field(front,"zoomReset")).getText().toString().equals(String.format(java.util.Locale.US,"%.1f×",max)),"Displayed ratio reflects supported maximum");
            capture("front",1);matchRequests(max);ok(Math.abs(activity.getPreferences(0).getFloat("zoom_"+field(front,"cameraId"),0)-max)<0.001,"Confirmed supported ratio replaces invalid saved preference");ok(nativeButton("Done"),"Exit after clamped-zoom capture");result.putString("result","PASS "+checks);return;
        }
        layout();
        choose(0);ok(Math.abs(ratio()-min)<0.001,"Zoom clamps at supported minimum");ok(!((View)field(front,"zoomOut")).isEnabled(),"Zoom-out disables at minimum");screenshot("zoom-minimum");capture("front",1);matchRequests(min);ok(pass()==front,"Camera stays open after minimum-zoom photo");
        if(max>min){ok(nativeButton("Zoom in"),"Actual zoom-in button");waitReady();ok(ratio()>min,"Zoom-in changes ratio");ok(nativeButton("Zoom out"),"Actual zoom-out button");waitReady();}
        SeekBar slider=(SeekBar)field(front,"zoomSlider");Bundle args=new Bundle();args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,1000);boolean[] adjusted={false};runOnMainSync(()->adjusted[0]=slider.performAccessibilityAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),args));ok(adjusted[0]||max==min,"Accessible slider can change zoom");waitReady();ok(Math.abs(ratio()-max)<0.001,"Slider reaches supported maximum");ok(!((View)field(front,"zoomIn")).isEnabled(),"Zoom-in disables at maximum");
        View reset=(View)field(front,"zoomReset");runOnMainSync(()->reset.performClick());waitReady();ok(Math.abs(ratio()-1)<0.001,"Ratio button resets to1x");screenshot("zoom-one");capture("front",2);matchRequests(1);
        float enlarged=Math.min(2,max);choose(enlarged);screenshot("zoom-enlarged");defer();ok(nativeButton("Capture front"),"Take zoomed photo with controlled delayed acknowledgement");awaitDeferred();
        for(String n:new String[]{"zoomOut","zoomIn","zoomReset","zoomSlider"})ok(!((View)field(front,n)).isEnabled(),"Zoom disabled while saving: "+n);
        Method blocked=front.getClass().getDeclaredMethod("setZoom",float.class);blocked.setAccessible(true);runOnMainSync(()->{try{blocked.invoke(front,1f);}catch(Exception e){throw new RuntimeException(e);}});ok(Math.abs(ratio()-enlarged)<0.001,"In-flight photo freezes selected zoom");
        js("window.receiveCapture=window.originalReceive;window.receiveCapture(window.deferredCapture)");waitReady();ok(js("state.batches[0].front.length===3").equals("true"),"Zoomed photo occupies exactly one position");matchRequests(enlarged);ok(nativeButton("Done"),"Done exits front pass");Thread.sleep(500);contains("Fronts (3)");click("Backs (0)");click("Capture next back");waitReady();ok(Math.abs(ratio()-enlarged)<0.001,"Back pass retains selected zoom");
        for(int i=1;i<=3;i++)capture("back",i);ok(nativeButton("Done"),"Done exits back pass");Thread.sleep(500);contains("Backs (3)");click("Review");click("Same order");ok(js("CardPass.pairs(state.batches[0])[0].back===state.batches[0].back[0].file").equals("true"),"Zoom preserves same-order pairing");click("Reversed order");ok(js("CardPass.pairs(state.batches[0])[0].back===state.batches[0].back[2].file").equals("true"),"Zoom preserves reversed pairing");click("Confirm all pairs match");click("Save ZIP");Thread.sleep(1500);ok(nativeButton("SAVE")||nativeButton("Save"),"Save paired zoom photos through DocumentsUI");contains("ZIP saved.");
        Class<?> cls=Class.forName("local.cardpass.CameraZoom");Method crop=cls.getDeclaredMethod("crop",Rect.class,float.class);crop.setAccessible(true);Rect sensor=new Rect(100,200,4100,3200);ok(crop.invoke(null,sensor,2f).equals(new Rect(1100,950,3100,2450)),"Fallback crop preserves nonzero sensor origin");ok(crop.invoke(null,sensor,Float.NaN).equals(sensor),"Invalid fallback zoom safely returns full sensor");
        result.putString("result","PASS "+checks);
    }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
