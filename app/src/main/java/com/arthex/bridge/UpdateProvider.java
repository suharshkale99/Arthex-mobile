package com.arthex.bridge;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
public final class UpdateProvider extends ContentProvider {
 @Override public boolean onCreate(){return true;}
 private File file(Uri u){if(!"/update.apk".equals(u.getPath()))throw new IllegalArgumentException("Unknown file");return new File(new File(getContext().getCacheDir(),"updates"),"update.apk");}
 @Override public String getType(Uri u){file(u);return "application/vnd.android.package-archive";}
 @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 @Override public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){File f=file(u);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;Object[] vals=new Object[cols.length];for(int i=0;i<cols.length;i++)vals[i]=OpenableColumns.DISPLAY_NAME.equals(cols[i])?"arthex-update.apk":OpenableColumns.SIZE.equals(cols[i])?f.length():null;MatrixCursor c=new MatrixCursor(cols);c.addRow(vals);return c;}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
