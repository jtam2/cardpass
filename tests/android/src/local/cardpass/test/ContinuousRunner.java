package local.cardpass.test;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import java.io.*;import java.lang.reflect.*;import java.nio.file.*;import org.json.*;
public class ContinuousRunner extends Runner {
 String phase;
 public void onCreate(Bundle args){phase=args.getString("phase","capture");super.onCreate(args);}
 Object pass()throws Exception{Field f=activity.getClass().getDeclaredField("cameraPass");f.setAccessible(true);return f.get(activity);}
 void waitReady()throws Exception{for(int i=0;i<120;i++){Object p=pass();if(p!=null){Field f=p.getClass().getDeclaredField("shutter");f.setAccessible(true);Button b=(Button)f.get(p);if(b.isEnabled())return;}Thread.sleep(100);}dumpNative();throw new Exception("Continuous camera did not become ready");}
 void capture(String side,int expected)throws Exception{waitReady();ok(nativeButton("Capture "+side),"Tap in-app shutter for "+side);for(int i=0;i<150;i++){if(js("state.batches[0]."+side+".length").equals(String.valueOf(expected))){waitReady();return;}Thread.sleep(100);}throw new Exception("Photo not committed");}
 void empty()throws Exception{JSONObject b=seed();b.put("front",new JSONArray()).put("back",new JSONArray()).put("reviewed",false);JSONObject state=new JSONObject().put("active",b.getString("id")).put("batches",new JSONArray().put(b));Files.write(new File(files,"batches.json").toPath(),state.toString().getBytes("UTF-8"));}
 public void onStart(){Bundle result=new Bundle();try{files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();
  if(phase.equals("upgrade")){open();ok(state().equals(new String(Files.readAllBytes(new File(out,"partial-expected.txt").toPath()),"UTF-8")),"Installing1.2 over1.1 retains existing batch and photoIDs");}
  else if(phase.equals("deny")){empty();open();getUiAutomation();click("Capture next front");Thread.sleep(1000);dumpNative();screenshot("continuous-permission");note(js("document.body.innerText"));boolean denied=false;for(int i=0;i<15&&!denied;i++){denied=nativeButton("Don’t allow")||nativeButton("Don't allow")||nativeButton("Don’t Allow")||nativeButton("DON’T ALLOW");if(!denied)Thread.sleep(200);}ok(denied,"Deny camera permission through Android dialog");Thread.sleep(700);ok(pass()==null,"Denied permission leaves no camera overlay");ok(js("!capturing&&state.batches[0].front.length===0").equals("true"),"Permission denial unlocks unchanged batch");contains("Camera permission");}
  else{
   empty();open();click("Capture next front");waitReady();Object frontPass=pass();screenshot("continuous-front-empty");
   for(int i=1;i<=3;i++){capture("front",i);ok(pass()==frontPass,"Front camera stays open after shot "+i);ok(js("state.batches[0].back.length").equals("0"),"Front capture leaves backpass untouched");}
   screenshot("continuous-front-three");ok(nativeButton("Done"),"Exit frontpass with Done");Thread.sleep(700);ok(pass()==null,"Done closes livecamera");contains("Fronts (3)");click("Backs (0)");click("Capture next back");waitReady();Object backPass=pass();for(int i=1;i<=3;i++){capture("back",i);ok(pass()==backPass,"Back camera stays open after shot "+i);}screenshot("continuous-back-three");ok(nativeButton("Done"),"Exit backpass with Done");Thread.sleep(700);contains("Backs (3)");ok(js("view==='back'").equals("true"),"Done returns to selected backpass");
   click("Review");click("Reversed order");disabled("Save ZIP");click("Confirm all pairs match");ok(js("new Set(state.batches[0].front.map(p=>p.id)).size===3").equals("true"),"Consecutive shots retain three distinct physicalcopyIDs");JSONObject batch=new JSONObject(new org.json.JSONTokener(js("JSON.stringify(state.batches[0])")).nextValue().toString());exportEncoding(batch);click("Save ZIP");Thread.sleep(1500);ok(nativeButton("SAVE")||nativeButton("Save"),"Save continuous-session batch through DocumentsUI");contains("ZIP saved.");
  }
  result.putString("result","PASS "+checks);
 }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
