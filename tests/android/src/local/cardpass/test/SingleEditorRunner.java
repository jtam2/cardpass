package local.cardpass.test;
import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;
public class SingleEditorRunner extends Runner {
 public void onStart(){Bundle result=new Bundle();AtomicInteger created=new AtomicInteger();Application.ActivityLifecycleCallbacks observer=new Application.ActivityLifecycleCallbacks(){
  public void onActivityCreated(Activity a,Bundle b){if(a.getClass().getName().equals("local.cardpass.MainActivity"))created.incrementAndGet();}
  public void onActivityStarted(Activity a){} public void onActivityResumed(Activity a){} public void onActivityPaused(Activity a){} public void onActivityStopped(Activity a){} public void onActivitySaveInstanceState(Activity a,Bundle b){} public void onActivityDestroyed(Activity a){}
 };
 Application app=(Application)getTargetContext().getApplicationContext();
 try{
  files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();seed();open();String before=state();app.registerActivityLifecycleCallbacks(observer);
  for(int flags:new int[]{Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK,Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NEW_DOCUMENT|Intent.FLAG_ACTIVITY_MULTIPLE_TASK}){
   Intent again=new Intent().setClassName("local.cardpass","local.cardpass.MainActivity").addFlags(flags);getTargetContext().startActivity(again);Thread.sleep(1200);
   ok(created.get()==0,"External launch flags "+flags+" reuse the existing editor");ok(!activity.isDestroyed(),"Existing editor remains live");ok(before.equals(state()),"Relaunch preserves batch state");
  }
  click("Batches");click("New batch");ok(js("state.batches.length===2").equals("true"),"New batch after relaunch preserves earlier batch");
  String after=state();runOnMainSync(()->activity.finish());open();ok(after.equals(state()),"Reopening retains both successfully saved batches");result.putString("result","PASS");
 }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{app.unregisterActivityLifecycleCallbacks(observer);try(FileOutputStream f=new FileOutputStream(new File(out,"single-editor-results.txt"))){f.write(log.toString().getBytes("UTF-8"));}catch(Exception e){}result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
