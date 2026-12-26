package com.praise.teachingstudio;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.ParcelFileDescriptor;
import java.io.*;
public class UpdateProvider extends ContentProvider{
 public boolean onCreate(){return true;}
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
 public String getType(Uri u){return "application/vnd.android.package-archive";}
 public Uri insert(Uri u,ContentValues v){return null;}
 public int delete(Uri u,String s,String[] a){return 0;}
 public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  File f=new File(getContext().getCacheDir(),"teaching-studio-update.apk");
  if(!f.exists())throw new FileNotFoundException("update not downloaded");
  return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
 }
}
