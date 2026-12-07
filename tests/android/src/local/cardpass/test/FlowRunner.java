package local.cardpass.test;
import android.app.*;import android.os.*;import android.graphics.Color;import org.json.*;import java.io.*;import java.nio.file.*;
public class FlowRunner extends Runner {
 String phase;
 @Override public void onCreate(Bundle args){phase=args.getString("phase","middle");super.onCreate(args);}
 void store(JSONObject batch)throws Exception{JSONObject value=new JSONObject().put("active",batch.getString("id")).put("batches",new JSONArray().put(batch));try(FileOutputStream f=new FileOutputStream(new File(files,"batches.json"))){f.write(value.toString().getBytes("UTF-8"));}}
 void take()throws Exception{Thread.sleep(1500);boolean fired=false;for(int i=0;i<12&&!fired;i++){fired=nativeButton("Shutter");if(!fired)Thread.sleep(400);}ok(fired,"Actual camera shutter");Thread.sleep(1800);ok(nativeButton("Done"),"Actual camera confirmation");Thread.sleep(1400);}
 void saveZip()throws Exception{click("Save ZIP");Thread.sleep(1500);ok(nativeButton("SAVE")||nativeButton("Save"),"Document picker saves repeated export");Thread.sleep(1500);contains("ZIP saved.");}
 public void onStart(){Bundle result=new Bundle();try{
  files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");out.mkdirs();getUiAutomation();
  if(phase.equals("middle")){
   JSONObject fixture=seed();JSONArray back=fixture.getJSONArray("back");String a=back.getJSONObject(2).getString("file"),c=back.getJSONObject(0).getString("file");fixture.put("back",new JSONArray().put(back.get(2)).put(back.get(0))).put("order","same");store(fixture);open();click("Review");contains("Counts differ");disabled("Save ZIP");click("Backs (2)");
   ok(js("(()=>{let b=[...document.querySelectorAll('button')].filter(e=>e.getAttribute('aria-label')==='Insert before')[1];b.click();return true})()").equals("true"),"Tap middle Insert before on C");take();
   ok(js("state.batches[0].back.length===3&&state.batches[0].back[0].file==="+JSONObject.quote(a)+"&&state.batches[0].back[2].file==="+JSONObject.quote(c)).equals("true"),"Real camera inserts middle photo without moving A/C identities");
   click("Review");ok(js("CardPass.pairs(state.batches[0])[1].back===state.batches[0].back[1].file").equals("true"),"New middle back pairs with middle front");disabled("Save ZIP");click("Confirm all pairs match");ok(js("!document.querySelector('[aria-label=\"Save ZIP\"]').disabled").equals("true"),"Corrected batch exports only after fresh confirmation");
  }else if(phase.equals("partial")){
   JSONObject fixture=seed();JSONArray front=new JSONArray();for(int i=0;i<2;i++)front.put(photo(image(1200,1600,"SAME CARD",Color.DKGRAY)));fixture.put("front",front).put("back",new JSONArray().put(photo(image(1200,1600,"BACK",Color.BLUE)))).put("order","same");store(fixture);open();contains("Fronts (2)");contains("Backs (1)");Files.write(new File(out,"partial-expected.txt").toPath(),state().getBytes("UTF-8"));ok(!front.getJSONObject(0).getString("id").equals(front.getJSONObject(1).getString("id")),"Identical photo copies have distinct IDs");
  }else{
   open();ok(state().equals(new String(Files.readAllBytes(new File(out,"partial-expected.txt").toPath()),"UTF-8")),"Partial duplicate-copy state survives real offline force-stop");contains("Fronts (2)");contains("Backs (1)");String ids=js("JSON.stringify(state.batches[0].front.map(p=>p.id))");click("Backs (1)");click("Capture next back");Thread.sleep(1500);ok(nativeButton("Capture back"),"Continuous back shutter");Thread.sleep(1500);ok(nativeButton("Done"),"Finish backpass");Thread.sleep(700);click("Review");disabled("Save ZIP");click("Confirm all pairs match");saveZip();click("Fronts (2)");click("Retake");take();click("Review");disabled("Save ZIP");click("Confirm all pairs match");saveZip();ok(ids.equals(js("JSON.stringify(state.batches[0].front.map(p=>p.id))")),"Both copy IDs stable across real retake and repeated saves");Files.write(new File(out,"duplicate-ids.txt").toPath(),ids.getBytes("UTF-8"));
  }
  result.putString("result","PASS");
 }catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{try(FileOutputStream f=new FileOutputStream(new File(out,"flow-"+phase+"-results.txt"))){f.write(log.toString().getBytes("UTF-8"));}catch(Exception e){}result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
