package com.wimbrooke.app;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.security.crypto.*;
import org.json.*;
import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

public class MainActivity extends Activity {
 // Window layout: preserve Android system bars and keep WebView within their safe content area.
 static final String URL="https://wimbrooke-enterprise-api.wimbrooke-investments-pvt-ltd.workers.dev/";
 static final int BT_REQ=91;
 WebView web; FrameLayout appRoot; LinearLayout splashView; long splashStartedAt; boolean pageReady=false; boolean splashFinished=false; final Handler splashHandler=new Handler(Looper.getMainLooper()); android.content.SharedPreferences store; LocalDb localDb; BluetoothSocket socket; BluetoothDevice printer; BroadcastReceiver discoveryReceiver; final java.util.Set<BluetoothDevice> discovered=java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<>());
 final UUID spp=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);getWindow().getDecorView().setSystemUiVisibility(0);if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(true);getWindow().setStatusBarColor(Color.rgb(9,13,22));getWindow().setNavigationBarColor(Color.BLACK);
  try{MasterKey k=new MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();store=EncryptedSharedPreferences.create(this,"wp_secure",k,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);localDb=new LocalDb(this);}catch(Exception e){new AlertDialog.Builder(this).setTitle("Secure storage unavailable").setMessage("Wimbrooke cannot safely store your sign-in session on this device. No unencrypted fallback will be used. Please update Android System components and try again.").setCancelable(false).setPositiveButton("Close",(dialog,which)->finish()).show();return;}
  appRoot=new FrameLayout(this);appRoot.setBackgroundColor(Color.rgb(9,13,22));setContentView(appRoot);splashStartedAt=SystemClock.elapsedRealtime();
  splashView=new LinearLayout(this);splashView.setGravity(Gravity.CENTER);splashView.setOrientation(LinearLayout.VERTICAL);splashView.setBackgroundColor(Color.rgb(9,13,22));ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.wimbrooke_logo_image);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);splashView.addView(logo,new LinearLayout.LayoutParams((int)(getResources().getDisplayMetrics().widthPixels*.82),(int)(getResources().getDisplayMetrics().widthPixels*.58)));ProgressBar p=new ProgressBar(this);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(54,54);pp.topMargin=28;splashView.addView(p,pp);
  web=new WebView(this);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setLoadsImagesAutomatically(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(false);s.setSupportZoom(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setCacheMode(WebSettings.LOAD_DEFAULT);CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);Bridge bridge=new Bridge();web.addJavascriptInterface(bridge,"WimbrookeOffline");web.addJavascriptInterface(bridge,"WimbrookeBluetooth");web.setWebChromeClient(new WebChromeClient(){@Override public boolean onConsoleMessage(ConsoleMessage message){if(message.messageLevel()==ConsoleMessage.MessageLevel.ERROR){String detail=message.message()+" ["+message.sourceId()+":"+message.lineNumber()+"]";if(detail.length()>240)detail=detail.substring(0,240);final String diagnostic=detail;runOnUiThread(()->{if(web!=null)web.evaluateJavascript("(function(){var e=document.getElementById('wp-login-error');if(e){e.textContent='App diagnostic: '+ "+JSONObject.quote(diagnostic)+";e.style.display='block';}})();",null);});}return true;}});web.setWebViewClient(new WebViewClient(){public void onPageFinished(WebView v,String u){pageReady=true;maybeFinishSplash();}public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){if(request.isForMainFrame()){pageReady=true;maybeFinishSplash();new AlertDialog.Builder(MainActivity.this).setTitle("Wimbrooke could not load").setMessage("Check your internet connection, then try again. Your saved sign-in session and offline data have not been cleared.").setCancelable(false).setPositiveButton("Retry",(d,w)->web.reload()).setNegativeButton("Close",(d,w)->finish()).show();}}public boolean shouldOverrideUrlLoading(WebView v,String u){Uri x=Uri.parse(u);String scheme=x.getScheme();if(!"https".equalsIgnoreCase(scheme)&&!"http".equalsIgnoreCase(scheme))return true;String h=x.getHost();if(h!=null&&h.equals("wimbrooke-enterprise-api.wimbrooke-investments-pvt-ltd.workers.dev"))return false;try{startActivity(new Intent(Intent.ACTION_VIEW,x));}catch(Exception ignored){}return true;}});appRoot.addView(web,new FrameLayout.LayoutParams(-1,-1));appRoot.addView(splashView,new FrameLayout.LayoutParams(-1,-1));try{web.getSettings().setAllowFileAccess(true);String bundledHtml;try(InputStream in=getAssets().open("wimbrooke.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[16384];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);bundledHtml=out.toString("UTF-8");}web.loadDataWithBaseURL(URL,bundledHtml,"text/html","UTF-8",null);}catch(Exception assetError){new AlertDialog.Builder(this).setTitle("Wimbrooke app files unavailable").setMessage("The bundled Wimbrooke interface could not be opened: "+assetError.getMessage()).setCancelable(false).setPositiveButton("Close",(d,w)->finish()).show();}
 }

 void maybeFinishSplash(){
  if(splashFinished||!pageReady)return;
  long remaining=4000-(SystemClock.elapsedRealtime()-splashStartedAt);
  if(remaining>0){splashHandler.postDelayed(this::maybeFinishSplash,remaining);return;}
  splashFinished=true;
  if(splashView!=null&&splashView.getParent()!=null){
   splashView.animate().alpha(0f).setDuration(550).withEndAction(()->{if(splashView!=null&&splashView.getParent()==appRoot)appRoot.removeView(splashView);}).start();
  }
 }

 static final String LOCAL_KEY_ALIAS="WimbrookeLocalDataKeyV1";
 static class LocalDb extends SQLiteOpenHelper {
  LocalDb(Context c){super(c,"wimbrooke_local.db",null,1);}
  public void onCreate(SQLiteDatabase db){
   db.execSQL("CREATE TABLE api_cache (branch TEXT NOT NULL, path TEXT NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(branch,path))");
   db.execSQL("CREATE TABLE local_records (branch TEXT NOT NULL, entity_type TEXT NOT NULL, record_id TEXT NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(branch,entity_type,record_id))");
   db.execSQL("CREATE TABLE sync_outbox (id TEXT PRIMARY KEY, branch TEXT NOT NULL, operation TEXT NOT NULL, entity_type TEXT NOT NULL, record_id TEXT NOT NULL, payload TEXT NOT NULL, revision TEXT, created_at INTEGER NOT NULL)");
   db.execSQL("CREATE INDEX idx_outbox_branch_created ON sync_outbox(branch,created_at)");
  }
  public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){}
 }
 javax.crypto.SecretKey localDataKey() throws Exception {
  java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  java.security.Key key=ks.getKey(LOCAL_KEY_ALIAS,null);
  if(key instanceof javax.crypto.SecretKey)return (javax.crypto.SecretKey)key;
  javax.crypto.KeyGenerator kg=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
  kg.init(new android.security.keystore.KeyGenParameterSpec.Builder(LOCAL_KEY_ALIAS,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
  return kg.generateKey();
 }
 String encryptLocal(String plain)throws Exception{
  javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,localDataKey());
  byte[] iv=cipher.getIV(),body=cipher.doFinal(plain.getBytes(java.nio.charset.StandardCharsets.UTF_8)),packed=new byte[iv.length+body.length];
  System.arraycopy(iv,0,packed,0,iv.length);System.arraycopy(body,0,packed,iv.length,body.length);
  return Base64.encodeToString(packed,Base64.NO_WRAP);
 }
 String decryptLocal(String encoded)throws Exception{
  byte[] packed=Base64.decode(encoded,Base64.NO_WRAP);if(packed.length<29)throw new IOException("Invalid encrypted local record");
  byte[] iv=Arrays.copyOfRange(packed,0,12),body=Arrays.copyOfRange(packed,12,packed.length);
  javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.DECRYPT_MODE,localDataKey(),new javax.crypto.spec.GCMParameterSpec(128,iv));
  return new String(cipher.doFinal(body),java.nio.charset.StandardCharsets.UTF_8);
 }
 String readLocalCache(String branch,String path){
  Cursor cursor=null;try{cursor=localDb.getReadableDatabase().query("api_cache",new String[]{"payload"},"branch=? AND path=?",new String[]{branch,path},null,null,null);if(!cursor.moveToFirst())return null;return decryptLocal(cursor.getString(0));}
  catch(Exception e){return null;}finally{if(cursor!=null)cursor.close();}
 }
 boolean writeLocalCache(String branch,String path,String data){
  try{ContentValues v=new ContentValues();v.put("branch",branch);v.put("path",path);v.put("payload",encryptLocal(data));v.put("updated_at",System.currentTimeMillis());return localDb.getWritableDatabase().insertWithOnConflict("api_cache",null,v,SQLiteDatabase.CONFLICT_REPLACE)!=-1;}
  catch(Exception e){return false;}
 }

 boolean online(){try{ConnectivityManager c=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);Network n=c.getActiveNetwork();NetworkCapabilities q=n==null?null:c.getNetworkCapabilities(n);return q!=null&&q.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&q.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception e){return false;}}
 JSONObject result(boolean ok,String error){JSONObject j=new JSONObject();try{j.put("ok",ok);if(error!=null)j.put("error",error);}catch(Exception ignored){}return j;}
 String derive(String p,byte[] salt)throws Exception{PBEKeySpec s=new PBEKeySpec(p.toCharArray(),salt,210000,256);byte[] b=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).getEncoded();s.clearPassword();return Base64.encodeToString(b,Base64.NO_WRAP);}
 boolean btPerm(){if(Build.VERSION.SDK_INT>=31)return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;return Build.VERSION.SDK_INT<23||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
 public class Bridge {
  @JavascriptInterface public boolean isOnline(){return online();}
  @JavascriptInterface public boolean saveSession(String user,String token){try{store.edit().putString("user",user).putString("token",token).apply();return true;}catch(Exception e){return false;}}
  @JavascriptInterface public String readSession(){try{String u=store.getString("user",null),t=store.getString("token",null);if(u==null||t==null)return "null";JSONObject j=new JSONObject();j.put("user",new JSONObject(u));j.put("token",t);return j.toString();}catch(Exception e){return "null";}}
  @JavascriptInterface public void clearSession(){store.edit().remove("user").remove("token").remove("login").remove("salt").remove("hash").apply();}
  @JavascriptInterface public boolean saveOfflineCredential(String id,String pass){try{byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);store.edit().putString("login",id.trim().toLowerCase(Locale.ROOT)).putString("salt",Base64.encodeToString(salt,2)).putString("hash",derive(pass,salt)).apply();return true;}catch(Exception e){return false;}}
  @JavascriptInterface public boolean verifyOfflineCredential(String id,String pass){try{String s=store.getString("salt",null),h=store.getString("hash",null);return s!=null&&h!=null&&id.trim().toLowerCase(Locale.ROOT).equals(store.getString("login",""))&&h.equals(derive(pass,Base64.decode(s,2)));}catch(Exception e){return false;}}
  @JavascriptInterface public String queueScopedChange(String branch,String op,String type,String record,String payload,String rev){try{JSONArray a=new JSONArray(store.getString("outbox","[]"));JSONObject row=new JSONObject();row.put("id",UUID.randomUUID().toString());row.put("branch",branch);row.put("operation",op);row.put("entityType",type);row.put("recordId",record);row.put("payload",new JSONObject(payload));row.put("revision",rev);row.put("createdAt",System.currentTimeMillis());for(int i=a.length()-1;i>=0;i--){JSONObject x=a.optJSONObject(i);if(x!=null&&branch.equals(x.optString("branch"))&&type.equals(x.optString("entityType"))&&record.equals(x.optString("recordId")))a.remove(i);}a.put(row);store.edit().putString("outbox",a.toString()).apply();return row.getString("id");}catch(Exception e){return "";}}
  @JavascriptInterface public String pendingScopedOutbox(String branch,int limit){try{JSONArray a=new JSONArray(store.getString("outbox","[]")),o=new JSONArray();for(int i=0;i<a.length()&&o.length()<Math.max(1,limit);i++){JSONObject x=a.optJSONObject(i);if(x!=null&&branch.equals(x.optString("branch")))o.put(x);}return o.toString();}catch(Exception e){return "[]";}}
  @JavascriptInterface public boolean acknowledgeScopedMutation(String branch,String id,String rev){try{JSONArray a=new JSONArray(store.getString("outbox","[]")),o=new JSONArray();boolean removed=false;for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;/* The web client passes the server updatedAt revision here, not the local outbox revision. Each queued replacement receives a fresh UUID, so branch+ID is the safe stale-ack guard. */boolean same=branch.equals(x.optString("branch"))&&id.equals(x.optString("id"));if(same&&!removed){removed=true;continue;}o.put(x);}if(removed)store.edit().putString("outbox",o.toString()).apply();return removed;}catch(Exception e){return false;}}
  @JavascriptInterface public String getScopedApiResponse(String branch,String path){String cached=readLocalCache(branch,path);return cached!=null?cached:store.getString("cache:"+branch+":"+path,null);}
  @JavascriptInterface public boolean cacheScopedApiResponse(String branch,String path,String data){if(writeLocalCache(branch,path,data))return true;try{store.edit().putString("cache:"+branch+":"+path,data).apply();return true;}catch(Exception e){return false;}}
    @JavascriptInterface public String downloadPdf(String data,String name){try{byte[] bytes=Base64.decode(data,Base64.DEFAULT);String n=name.replaceAll("[^A-Za-z0-9._-]","_");if(!n.toLowerCase(Locale.ROOT).endsWith(".pdf"))n+=".pdf";Uri uri;if(Build.VERSION.SDK_INT>=29){ContentValues v=new ContentValues();v.put(MediaStore.Downloads.DISPLAY_NAME,n);v.put(MediaStore.Downloads.MIME_TYPE,"application/pdf");v.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Wimbrooke");uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("Cannot create PDF");try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Cannot open PDF output");out.write(bytes);}}else{File dir=new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"Wimbrooke");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create PDF folder");File file=new File(dir,n);try(FileOutputStream out=new FileOutputStream(file)){out.write(bytes);}uri=androidx.core.content.FileProvider.getUriForFile(MainActivity.this,getPackageName()+".files",file);}JSONObject j=result(true,null);j.put("uri",uri.toString());j.put("name",n);return j.toString();}catch(Exception e){return result(false,e.getMessage()).toString();}}
  @JavascriptInterface public boolean openPdf(String uri){try{final Uri file=Uri.parse(uri);runOnUiThread(()->{try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(file,"application/pdf");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception ignored){}});return true;}catch(Exception e){return false;}}
  @JavascriptInterface public boolean scheduleNotificationCheck(){return true;}
  @JavascriptInterface public boolean isSupported(){return BluetoothAdapter.getDefaultAdapter()!=null;}
  @JavascriptInterface public boolean hasPermissions(){return btPerm();}
  @JavascriptInterface public String requestPermissions(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=31)MainActivity.this.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},BT_REQ);else if(Build.VERSION.SDK_INT>=23)MainActivity.this.requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},BT_REQ);});return result(true,null).toString();}
    @JavascriptInterface public String startDiscovery(){try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null)return result(false,"Bluetooth unavailable").toString();if(!btPerm()){requestPermissions();return result(false,"Bluetooth permissions requested; allow them, then retry").toString();}if(!a.isEnabled())return result(false,"Turn on Bluetooth").toString();discovered.clear();if(discoveryReceiver==null){discoveryReceiver=new BroadcastReceiver(){public void onReceive(Context context,Intent intent){if(BluetoothDevice.ACTION_FOUND.equals(intent.getAction())){BluetoothDevice d=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);if(d!=null)discovered.add(d);}if(BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(intent.getAction())&&web!=null)runOnUiThread(()->web.evaluateJavascript("if(window.wpBluetoothUpdate)window.wpBluetoothUpdate();",null));}};IntentFilter filter=new IntentFilter(BluetoothDevice.ACTION_FOUND);filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);if(Build.VERSION.SDK_INT>=33)registerReceiver(discoveryReceiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(discoveryReceiver,filter);}if(a.isDiscovering())return result(true,null).toString();boolean started=a.startDiscovery();return result(started,started?null:"Bluetooth discovery could not start").toString();}catch(Exception e){return result(false,e.getMessage()).toString();}}
    @JavascriptInterface public String getDevices(){try{JSONArray a=new JSONArray();BluetoothAdapter b=BluetoothAdapter.getDefaultAdapter();HashSet<String> seen=new HashSet<>();JSONArray recent=new JSONArray(store.getString("bt_recent_devices","[]"));if(b!=null&&btPerm()){for(int i=0;i<recent.length();i++){JSONObject r=recent.optJSONObject(i);if(r==null)continue;String address=r.optString("address","");if(!BluetoothAdapter.checkBluetoothAddress(address)||!seen.add(address))continue;JSONObject j=new JSONObject();j.put("name",r.optString("name","Recent printer"));j.put("address",address);j.put("paired",false);j.put("recent",true);a.put(j);}for(BluetoothDevice d:b.getBondedDevices()){if(!seen.add(d.getAddress()))continue;JSONObject j=new JSONObject();j.put("name",d.getName()==null?"Bluetooth printer":d.getName());j.put("address",d.getAddress());j.put("paired",true);j.put("recent",false);a.put(j);}for(BluetoothDevice d:discovered){if(!seen.add(d.getAddress()))continue;JSONObject j=new JSONObject();j.put("name",d.getName()==null?"Bluetooth device":d.getName());j.put("address",d.getAddress());j.put("paired",false);j.put("recent",false);a.put(j);}}JSONObject j=new JSONObject();j.put("devices",a);j.put("ok",true);j.put("discovering",b!=null&&b.isDiscovering());return j.toString();}catch(Exception e){return "{\"devices\":[]}";}}
    @JavascriptInterface public String connect(String address){BluetoothSocket candidate=null;try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null||!btPerm())return result(false,"Bluetooth permission required").toString();if(!BluetoothAdapter.checkBluetoothAddress(address))return result(false,"Invalid printer address").toString();if(a.isDiscovering())a.cancelDiscovery();try{if(socket!=null)socket.close();}catch(Exception ignored){}socket=null;printer=null;BluetoothDevice d=a.getRemoteDevice(address);candidate=d.createRfcommSocketToServiceRecord(spp);candidate.connect();socket=candidate;printer=d;try{JSONArray recent=new JSONArray(store.getString("bt_recent_devices","[]")),updated=new JSONArray();JSONObject saved=new JSONObject();saved.put("name",d.getName()==null?"Bluetooth printer":d.getName());saved.put("address",d.getAddress());updated.put(saved);for(int i=0;i<recent.length()&&updated.length()<8;i++){JSONObject item=recent.optJSONObject(i);if(item!=null&&!d.getAddress().equals(item.optString("address")))updated.put(item);}store.edit().putString("bt_recent_devices",updated.toString()).apply();}catch(Exception ignored){}return result(true,null).toString();}catch(Exception e){try{if(candidate!=null)candidate.close();}catch(Exception ignored){}return result(false,e.getMessage()==null?"Could not connect to printer":e.getMessage()).toString();}}
  @JavascriptInterface public String disconnect(){try{if(socket!=null)socket.close();}catch(Exception ignored){}socket=null;printer=null;return result(true,null).toString();}
  @JavascriptInterface public String getStatus(){JSONObject j=result(true,null);try{j.put("connected",socket!=null&&socket.isConnected());j.put("name",printer==null?"":printer.getName());}catch(Exception ignored){}return j.toString();}
    // Keep receipt rasterization and Bluetooth writes off the WebView JavaScript bridge thread.
    @JavascriptInterface public void printReceiptHtmlAsync(String html,String paper,String width,String requestId){
     new Thread(()->{
      String response=printReceiptHtml(html,paper,width);
      runOnUiThread(()->{
       if(web!=null){
        String script="if(window.wpBluetoothPrintResult)window.wpBluetoothPrintResult("+JSONObject.quote(requestId)+","+JSONObject.quote(response)+");";
        web.evaluateJavascript(script,null);
       }
      });
     },"WimbrookeReceiptPrint").start();
    }
    @JavascriptInterface public String printReceipt(String html,String paper,String width){return printReceiptHtml(html,paper,width);}
    @JavascriptInterface public String printReceiptHtml(String html,String paper,String width){
   try{
    if(html==null||html.trim().isEmpty())return result(false,"Receipt content is empty; no printable HTML was received").toString();
    if(socket==null||!socket.isConnected())return result(false,"Connect a Bluetooth printer first").toString();
    String p=paper==null?"":paper.replaceAll("[^0-9]","");
    final int targetWidth="58".equals(p)?384:("110".equals(p)?832:576);
    final Bitmap[] rendered=new Bitmap[1];final Exception[] failure=new Exception[1];
    final java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
    runOnUiThread(()->{
     try{
      WebView w=new WebView(MainActivity.this);w.setBackgroundColor(Color.WHITE);w.setLayerType(View.LAYER_TYPE_SOFTWARE,null);
      // Attach the renderer inside the app's actual content viewport, behind the
      // main WebView. Negative/off-screen placement can cause Android WebView to
      // skip compositing and return an all-white bitmap on some devices.
      if(appRoot==null)throw new IOException("Android receipt renderer has no app window");
      w.setAlpha(1f);w.setX(0);w.setY(0);w.setClickable(false);w.setFocusable(false);
      w.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
      int initialViewportHeight=Math.max(600,getResources().getDisplayMetrics().heightPixels);
      appRoot.addView(w,0,new FrameLayout.LayoutParams(targetWidth,initialViewportHeight,Gravity.TOP|Gravity.START));
      final Runnable cleanup=()->{try{if(w.getParent() instanceof ViewGroup)((ViewGroup)w.getParent()).removeView(w);}catch(Exception ignored){}try{w.destroy();}catch(Exception ignored){}};
      WebSettings settings=w.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setDefaultTextEncodingName("UTF-8");settings.setUseWideViewPort(false);settings.setLoadWithOverviewMode(false);
      w.setWebViewClient(new WebViewClient(){
       private boolean captured=false;
       private void capture(){
        if(captured)return;captured=true;
        try{
         // Avoid waiting for evaluateJavascript: some Android WebView versions
         // never deliver its callback for a hidden receipt-rendering WebView.
         w.measure(View.MeasureSpec.makeMeasureSpec(targetWidth,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
         int contentHeight=(int)Math.ceil(w.getContentHeight()*w.getScale());
         int h=Math.max(1,Math.min(12000,contentHeight>0?contentHeight:w.getMeasuredHeight()));
         if(h<=1)throw new IOException("Receipt page loaded but Android WebView reported zero content height");
         ViewGroup.LayoutParams renderParams=w.getLayoutParams();renderParams.width=targetWidth;renderParams.height=h;w.setLayoutParams(renderParams);
         w.measure(View.MeasureSpec.makeMeasureSpec(targetWidth,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));w.layout(0,0,targetWidth,h);w.setDrawingCacheEnabled(false);
         Bitmap bm=Bitmap.createBitmap(targetWidth,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bm);canvas.drawColor(Color.WHITE);w.draw(canvas);
         // Inspect a dense sample across the bitmap. A coarse 40x40 grid can
         // miss narrow thermal text and incorrectly classify a valid receipt as blank.
         int inkSamples=0;
         for(int y=0;y<h&&inkSamples<8;y+=2){
          for(int x=0;x<targetWidth&&inkSamples<8;x+=2){
           int color=bm.getPixel(x,y);
           int gray=(Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000;
           if(Color.alpha(color)>0&&gray<245)inkSamples++;
          }
         }
         if(inkSamples<8){bm.recycle();throw new IOException("Receipt image is empty after WebView capture. The receipt preview did not paint any visible content.");}
         // Crop the WebView's trailing viewport/blank page area. Keep every printed
         // row (including the footer) and a small finishing margin for the cutter.
         int lastInk=-1;
         // Ignore faint paper texture/ghost pixels below the actual receipt text.
         // A printed row must contain at least two genuinely dark pixels.
         for(int yy=h-1;yy>=0&&lastInk<0;yy--){
          int darkPixels=0;
          for(int xx=0;xx<targetWidth;xx++){
           int color=bm.getPixel(xx,yy);
           int gray=(Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000;
           if(Color.alpha(color)>0&&gray<215&&++darkPixels>=2){lastInk=yy;break;}
          }
         }
         if(lastInk<0){bm.recycle();throw new IOException("Receipt image contains no printable content.");}
         int croppedHeight=Math.min(h,Math.max(1,lastInk+6));
         if(croppedHeight<h){Bitmap trimmed=Bitmap.createBitmap(bm,0,0,targetWidth,croppedHeight);bm.recycle();bm=trimmed;}
         rendered[0]=bm;
        }catch(Exception e){failure[0]=e;}finally{cleanup.run();latch.countDown();}
       }
       @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){
        // Some Android WebView versions fail to deliver onPageFinished for an
        // off-screen renderer. Keep a bounded fallback so printing cannot hang.
        view.postDelayed(()->{if(!captured)capture();},5000);
       }
       @Override public void onPageFinished(WebView view,String url){
        // Wait for WebView's compositor to commit the loaded receipt before drawing.
        if(Build.VERSION.SDK_INT>=23){
         view.postVisualStateCallback(SystemClock.uptimeMillis(),new WebView.VisualStateCallback(){
          @Override public void onComplete(long requestId){view.postDelayed(()->capture(),350);}
         });
        }else{
         view.postDelayed(()->capture(),1200);
        }
       }
       @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){if(request.isForMainFrame()){failure[0]=new IOException("Receipt page failed to render: "+error.getDescription());if(!captured){captured=true;cleanup.run();latch.countDown();}}}
      });
      w.loadDataWithBaseURL(URL,html,"text/html","UTF-8",null);
     }catch(Exception e){failure[0]=e;latch.countDown();}
    });
    if(!latch.await(25,java.util.concurrent.TimeUnit.SECONDS)||rendered[0]==null)throw new IOException(failure[0]==null?"Receipt rendering timed out":failure[0].getMessage());
    Bitmap src=rendered[0];int w=src.getWidth(),h=src.getHeight();OutputStream out=socket.getOutputStream();
    // Legacy ESC/POS 24-dot bit image is supported by a wider range of
    // low-cost Bluetooth printers than GS v 0 raster mode.
    out.write(new byte[]{27,64,27,51,24});
    for(int y=0;y<h;y+=24){
     byte[] band=new byte[w*3];
     for(int x=0;x<w;x++)for(int yy=0;yy<24&&y+yy<h;yy++){
      int color=src.getPixel(x,y+yy);
      int gray=(Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000;
      if(gray<215)band[x*3+(yy/8)]|=(byte)(0x80>>(yy%8));
     }
     out.write(new byte[]{27,42,33,(byte)(w&255),(byte)((w>>8)&255)});
     out.write(band);
     out.write(10);
    }
    out.write(new byte[]{27,50,10,29,86,0});out.flush();src.recycle();return result(true,null).toString();
   }catch(Exception e){return result(false,e.getMessage()==null?"Receipt printing failed":e.getMessage()).toString();}
  }
 }
 @Override protected void onDestroy(){try{if(discoveryReceiver!=null)unregisterReceiver(discoveryReceiver);}catch(Exception ignored){}try{if(socket!=null)socket.close();}catch(Exception ignored){}if(web!=null)web.destroy();super.onDestroy();}
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==BT_REQ){final boolean granted=btPerm();if(web!=null)web.post(()->web.evaluateJavascript("if(window.wpBluetoothPermissionResult)window.wpBluetoothPermissionResult("+granted+");",null));}}
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else new AlertDialog.Builder(this).setMessage("Exit Wimbrooke?").setNegativeButton("Stay",null).setPositiveButton("Exit",(d,w)->finish()).show();}
}
