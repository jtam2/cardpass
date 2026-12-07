package local.cardpass.test;
import android.app.*;import android.content.*;import android.net.Uri;import android.os.*;import org.json.*;import java.io.*;import java.lang.reflect.*;import java.util.*;import java.util.zip.*;
public class DestinationRunner extends Runner {
 public void onStart(){Bundle result=new Bundle();try{
  files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();JSONObject batch=seed();open();File meta=new File(files,"batches.json"),photo=new File(files,"originals/"+batch.getJSONArray("front").getJSONObject(0).getString("file"));String metaHash=hash(meta),photoHash=hash(photo);File exports=new File(files,"exports");exports.mkdirs();File archive=new File(exports,"CardPass-"+UUID.randomUUID()+".zip");try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){zip.putNextEntry(new ZipEntry("probe.txt"));zip.write("fixture".getBytes("UTF-8"));zip.closeEntry();}
  Field saving=activity.getClass().getDeclaredField("saving");saving.setAccessible(true);Method callback=activity.getClass().getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);callback.setAccessible(true);
  click("Review");click("Reversed order");click("Confirm all pairs match");saving.set(activity,archive.getName());click("Save ZIP");Thread.sleep(900);ok(archive.getName().equals(saving.get(activity)),"Outstanding document choice cannot be replaced by another export");contains("Finish or cancel the Android save destination");ok(js("exporting===false").equals("true"),"Refused second export releases UI preparation state");
  metaHash=hash(meta);photoHash=hash(photo);
  Uri granted=Uri.parse("content://local.cardpass.test.slow/document/granted");grantDestination("granted");
  Uri[] destinations={Uri.fromFile(meta),Uri.fromFile(photo),Uri.parse("content://local.cardpass.files/captures/"+photo.getName()),Uri.parse("content://local.cardpass.test.slow/output.zip"),Uri.parse("content://local.cardpass.test.slow/document/ungranted"),granted};
  for(int i=0;i<destinations.length;i++){
   saving.set(activity,archive.getName());Intent response=new Intent().setData(destinations[i]);if(i!=destinations.length-1)response.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);runOnMainSync(()->{try{callback.invoke(activity,2,Activity.RESULT_OK,response);}catch(Exception e){throw new RuntimeException(e);}});pause();contains("unsupported or unauthorized destination");ok(metaHash.equals(hash(meta))&&photoHash.equals(hash(photo)),"Rejected destination "+i+" preserves batch and original hashes");ok(js("exporting===false").equals("true"),"Rejected destination starts no export worker");
  }
  result.putString("result","PASS");
 }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{try(FileOutputStream f=new FileOutputStream(new File(out,"destination-results.txt"))){f.write(log.toString().getBytes("UTF-8"));}catch(Exception e){}result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
