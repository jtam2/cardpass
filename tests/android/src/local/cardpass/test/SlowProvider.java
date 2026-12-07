package local.cardpass.test;
import android.content.*;import android.database.Cursor;import android.net.Uri;import android.os.ParcelFileDescriptor;import java.io.*;
public class SlowProvider extends ContentProvider {
 public boolean onCreate(){return true;}
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {
  try {ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();new Thread(()->{
   try(InputStream input=new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]);OutputStream output=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"slow-output.zip"))){Thread.sleep(uri.getQueryParameter("delay") == null ? 2200 : 5000);byte[] bytes=new byte[8192];int n;while((n=input.read(bytes))!=-1)output.write(bytes,0,n);}catch(Exception e){throw new RuntimeException(e);}
  }).start();return pipe[1];}catch(IOException e){throw new FileNotFoundException(e.toString());}
 }
 public String getType(Uri uri){return "application/zip";} public Cursor query(Uri u,String[]p,String s,String[]a,String o){return null;}public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}public int update(Uri u,ContentValues v,String s,String[]a){throw new UnsupportedOperationException();}public int delete(Uri u,String s,String[]a){throw new UnsupportedOperationException();}
}
