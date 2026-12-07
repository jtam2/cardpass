package local.cardpass.test;
import android.app.Activity;import android.os.Bundle;import android.content.Intent;import android.provider.DocumentsContract;
/** Test-only permission issuer for the disposable slow document provider. */
public class GrantActivity extends Activity {
 @Override public void onCreate(Bundle state){super.onCreate(state);grantUriPermission("local.cardpass",DocumentsContract.buildDocumentUri("local.cardpass.test.slow",getIntent().getStringExtra("document")),Intent.FLAG_GRANT_WRITE_URI_PERMISSION);finish();}
}
