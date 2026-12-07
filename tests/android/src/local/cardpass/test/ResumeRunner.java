package local.cardpass.test;
import android.app.*;import android.os.*;import java.io.*;import java.nio.file.*;
public class ResumeRunner extends Runner {
 public void onStart(){Bundle result=new Bundle();try{files=getTargetContext().getFilesDir();out=new File(getTargetContext().getExternalFilesDir(null),"verification");String expected=new String(Files.readAllBytes(new File(out,"expected-state.txt").toPath()),"UTF-8");open();ok(expected.equals(js("JSON.stringify(state)")),"Full batch state and IDs survive force-stop/relaunch");contains("Fronts (3)");contains("Backs (3)");screenshot("10-force-stop-resume");result.putString("result","PASS");}catch(Throwable e){note("FAIL "+e);result.putString("result","FAIL");}finally{try(FileOutputStream f=new FileOutputStream(new File(out,"resume-results.txt"))){f.write(log.toString().getBytes("UTF-8"));}catch(Exception e){}result.putString("stream",log.toString());finish(Activity.RESULT_OK,result);}}
}
