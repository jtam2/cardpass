package local.cardpass.test;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.*;import android.provider.*;import java.io.*;
/** Disposable instrumentation provider; intentionally permits test URI grants. */
public class SlowProvider extends DocumentsProvider {
 public boolean onCreate(){return true;}
 public Cursor queryRoots(String[] p){return new MatrixCursor(new String[]{DocumentsContract.Root.COLUMN_ROOT_ID,DocumentsContract.Root.COLUMN_DOCUMENT_ID,DocumentsContract.Root.COLUMN_TITLE});}
 public Cursor queryDocument(String id,String[] p){MatrixCursor c=new MatrixCursor(new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS});c.addRow(new Object[]{id,id,"application/zip",DocumentsContract.Document.FLAG_SUPPORTS_WRITE});return c;}
 public Cursor queryChildDocuments(String id,String[] p,String sort){return queryDocument(id,p);}
 public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal)throws FileNotFoundException {
  try {ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();new Thread(()->{
   try(InputStream input=new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]);OutputStream output=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"slow-output.zip"))){if(id.equals("stalled")) { File release=new File(getContext().getExternalFilesDir(null),"release-stall"); while(!release.exists()) Thread.sleep(100); } else Thread.sleep(id.equals("slow5")?5000:2200);byte[] bytes=new byte[8192];int n;while((n=input.read(bytes))!=-1)output.write(bytes,0,n);}catch(Exception e){throw new RuntimeException(e);}
  }).start();return pipe[1];}catch(IOException e){throw new FileNotFoundException(e.toString());}
 }
}
