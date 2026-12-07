package local.cardpass.test;
import android.app.Activity;import android.os.Bundle;import android.content.Intent;import android.provider.DocumentsContract;
/** Test-only permission issuer for the disposable slow document provider. */
public class GrantActivity extends Activity {
 @Override public void onCreate(Bundle state){super.onCreate(state);String id=getIntent().getStringExtra("document");java.io.File marker=new java.io.File(getExternalFilesDir(null),"release-stall");if("stalled".equals(id))marker.delete();if("release-stall".equals(id)){try{marker.createNewFile();}catch(java.io.IOException e){throw new RuntimeException(e);}finish();return;}grantUriPermission("local.cardpass",DocumentsContract.buildDocumentUri("local.cardpass.test.slow",getIntent().getStringExtra("document")),Intent.FLAG_GRANT_WRITE_URI_PERMISSION);finish();}
}
