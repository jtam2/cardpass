package local.cardpass.test;
import android.app.*;import android.content.*;import android.os.*;import android.net.Uri;import org.json.*;import java.io.*;import java.nio.file.*;import java.lang.reflect.*;import java.util.UUID;
public class CaptureBudgetRunner extends Runner {
 void callback(String name)throws Exception {
  JSONObject pending=new JSONObject().put("batch","test-batch").put("side","front").put("index",3).put("operation","insert").put("file",name).put("request",60000);
  Files.write(new File(files,"capture.json").toPath(),pending.toString().getBytes("UTF-8"));
  Method method=activity.getClass().getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);method.setAccessible(true);
  long start=System.nanoTime();runOnMainSync(()->{try{method.invoke(activity,60000,Activity.RESULT_OK,null);}catch(Exception e){throw new RuntimeException(e);}});
  long ms=(System.nanoTime()-start)/1000000;note("Activity result returned in "+ms+" ms");ok(ms<500,"Photo finalization returns promptly to Android");
  for(int i=0;i<60&&new File(files,"capture.json").exists();i++)Thread.sleep(100);
 }
 public void onStart(){Bundle result=new Bundle();try{
  files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();JSONObject fixture=seed();open();
  String before=state();File original=new File(files,"originals/"+fixture.getJSONArray("front").getJSONObject(0).getString("file"));String originalHash=hash(original);
  String large=UUID.randomUUID()+".jpg";File largeFile=new File(files,"captures/"+large);try(RandomAccessFile f=new RandomAccessFile(largeFile,"rw")){f.setLength(64000001L);}callback(large);contains("64 MB");ok(before.equals(state()),"Oversized capture does not alter batch or positions");ok(!new File(files,"originals/"+large).exists(),"Oversized capture never published as original");ok(!new File(files,"captures/"+large+".accepting").exists(),"Oversized capture leaves no incomplete work file");
  String limit=UUID.randomUUID()+".jpg";File staged=new File(files,"captures/"+limit);Files.copy(original.toPath(),staged.toPath());long length=staged.length();boolean rejected=false;
  try(ParcelFileDescriptor fd=getTargetContext().getContentResolver().openFileDescriptor(Uri.parse("content://local.cardpass.files/captures/"+limit),"rw");FileOutputStream stream=new FileOutputStream(fd.getFileDescriptor())){stream.getChannel().position(63999999L);stream.write(new byte[]{1,2});}catch(IOException expected){rejected=true;}
  ok(rejected,"Provider blocks a write crossing the 64 MB boundary");ok(staged.length()<=64000000L,"Provider never permits staging beyond 64 MB");callback(limit);contains("size or storage budget");ok(before.equals(state()),"Budget-rejected camera output cannot advance slot");ok(!new File(files,"originals/"+limit).exists(),"Rejected partial output never becomes original");
  String low=UUID.randomUUID()+".jpg";Files.copy(original.toPath(),new File(files,"captures/"+low).toPath());Class<?> job=Class.forName("local.cardpass.CaptureJob",true,activity.getClassLoader());Method prepare=job.getDeclaredMethod("prepareOriginal",Context.class,String.class,long.class);prepare.setAccessible(true);boolean lowRejected=false;
  try{prepare.invoke(null,getTargetContext(),low,32000000L);}catch(InvocationTargetException expected){lowRejected=expected.getCause() instanceof IOException;}
  ok(lowRejected,"Injected low-storage budget rejects capture before copying");ok(!new File(files,"originals/"+low).exists(),"Low-budget capture leaves no partial original");ok(before.equals(state())&&originalHash.equals(hash(original)),"All rejected captures preserve existing batch and original bytes");
  String valid=UUID.randomUUID()+".jpg";File validFile=new File(files,"captures/"+valid);Files.copy(original.toPath(),validFile.toPath());try(RandomAccessFile f=new RandomAccessFile(validFile,"rw")){f.setLength(32000000L);}String acceptedHash=hash(validFile);callback(valid);
  ok(js("state.batches[0].front.length").equals("4"),"Valid large JPEG finalized asynchronously into exactly one position");ok(acceptedHash.equals(hash(new File(files,"originals/"+valid))),"Accepted large photo retains exact original bytes");ok(!new File(files,"captures/"+valid+".accepting").exists(),"Published capture leaves no partial work file");ok(originalHash.equals(hash(original)),"Existing original preserved after successful finalization");
  result.putString("result","PASS "+checks);
 }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
