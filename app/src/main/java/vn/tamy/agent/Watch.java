package vn.tamy.agent;
import android.app.*;import android.app.job.*;import android.content.*;import android.os.*;import android.media.*;import android.net.Uri;import android.speech.tts.*;import java.util.*;import java.time.*;import org.json.*;import java.util.concurrent.*;
public class Watch extends JobService {
 static SharedPreferences p(Context c){return c.getSharedPreferences("MainActivity",0);}
 static void schedule(Context c){JobScheduler js=c.getSystemService(JobScheduler.class);if(p(c).getBoolean("watch",false))js.schedule(new JobInfo.Builder(413,new ComponentName(c,Watch.class)).setPeriodic(900000).setPersisted(true).build());else js.cancel(413);}
 static synchronized boolean ingest(Context c,String text,long when){
 String type=Logic.type(text);if(type.isEmpty())return false;
 String k="alert."+Instant.ofEpochMilli(when).atZone(ZoneId.systemDefault()).toLocalDate()+"."+UUID.nameUUIDFromBytes(Logic.norm(text).getBytes());
 if(p(c).contains(k))return false;String deadline=Logic.deadline(text);String msg=type+(deadline.isEmpty()?"":" • Hạn "+deadline)+"\n"+text.substring(0,Math.min(450,text.length()));
 add(c,k,msg,System.currentTimeMillis());return true;}
 static void add(Context c,String k,String msg,long time){p(c).edit().putString(k,msg).putLong("due."+k,time).apply();if(time<=System.currentTimeMillis())notifyNow(c,k,msg);}
 static void demo(Context c){notifyNow(c,"demo","THỬ NGHIỆM • UPDATE lịch bay CXR\nĐây là thông báo mẫu trên máy.");}
 static void notifyNow(Context c,String k,String msg){
 SharedPreferences p=p(c);p.edit().putLong("due."+k,System.currentTimeMillis()+3600000).apply();
 NotificationManager nm=c.getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("ops","Nhắc việc và điều hành",NotificationManager.IMPORTANCE_HIGH));
 PendingIntent pi=PendingIntent.getActivity(c,10,new Intent(c,MainActivity.class).putExtra("tasks",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 nm.notify(k.hashCode(),new Notification.Builder(c,"ops").setSmallIcon(android.R.drawable.ic_dialog_info).setVisibility(Notification.VISIBILITY_PRIVATE).setContentTitle("Tamy • "+msg.split("\n")[0]).setContentText(msg.replace('\n',' ')).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(pi).setAutoCancel(true).build());
 if(p.getBoolean("voice",false))speak(c.getApplicationContext(),msg);
 if(!k.equals("demo")&&p.getBoolean("forward",false)&&!p.getString("bot","").isEmpty())new Thread(()->{try{Net.request("https://api.telegram.org/bot"+p.getString("bot","")+"/sendMessage",null,new JSONObject().put("chat_id",p.getString("room","")).put("text",msg));p.edit().putString("tgState","Telegram • Đã gửi").apply();}catch(Exception e){p.edit().putString("tgState","Telegram • Lỗi gửi").apply();}}).start();}
 static TextToSpeech speaker;static AudioFocusRequest focus;
 static void speak(Context c,String msg){Handler h=new Handler(Looper.getMainLooper());h.post(()->{
 AudioManager am=c.getSystemService(AudioManager.class);if(speaker!=null)speaker.shutdown();if(focus!=null)am.abandonAudioFocusRequest(focus);
 focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setOnAudioFocusChangeListener(x->{}).build();am.requestAudioFocus(focus);
 TextToSpeech[] t=new TextToSpeech[1];speaker=t[0]=new TextToSpeech(c,s->{if(s==0&&speaker==t[0]){speaker.setLanguage(Locale.forLanguageTag("vi-VN"));speaker.speak(msg,0,null,"notice");}});
 AudioFocusRequest f=focus;h.postDelayed(()->{am.abandonAudioFocusRequest(f);if(speaker==t[0]){speaker.shutdown();speaker=null;}},Math.min(60000,3000+msg.length()*85));});}
 static String summary(Context c){StringBuilder b=new StringBuilder();int count=0;for(Map.Entry<String,?> e:p(c).getAll().entrySet())if(e.getKey().startsWith("alert.")&&!p(c).getBoolean("done."+e.getKey(),false)){if(count++<4)b.append("\n").append(e.getValue());}return "Bạn có "+count+" việc đang theo dõi."+b;}
 static synchronized void tick(Context c){
 SharedPreferences p=p(c);long now=System.currentTimeMillis();for(String k:p.getAll().keySet())if(k.startsWith("alert.")&&!p.getBoolean("done."+k,false)&&p.getLong("due."+k,Long.MAX_VALUE)<=now)notifyNow(c,k,p.getString(k,""));
 int hour=LocalTime.now().getHour();String slot=LocalDate.now()+"-"+hour;
 if((hour==7||hour==19)&&p.getBoolean("brief",false)&&!slot.equals(p.getString("last",""))){p.edit().putString("last",slot).apply();notifyNow(c,"brief","Bản tin "+(hour==7?"sáng":"tối")+"\n"+summary(c));}
 String token=p.getString("gmail","");if(token.isEmpty()){p.edit().putString("state","Gmail • chỉ theo dõi thông báo trên máy; chưa cấp quyền API").apply();return;}
 try{
 String base="https://gmail.googleapis.com/gmail/v1/users/me/messages";
 JSONArray list=Net.request(base+"?maxResults=30&q="+Uri.encode("newer_than:2d {CXR \"Cam Ranh\" \"Read & Sign\" \"Read and Sign\" RNS}"),token,null).optJSONArray("messages");
 if(list!=null)for(int i=0;i<list.length();i++){String id=list.getJSONObject(i).getString("id");if(p.contains("msg."+id))continue;
 JSONObject m=Net.request(base+"/"+id+"?format=full&fields=snippet,internalDate,payload(headers)",token,null);
 JSONArray a=m.getJSONObject("payload").getJSONArray("headers");String subject="";for(int x=0;x<a.length();x++){JSONObject v=a.getJSONObject(x);if(v.getString("name").equalsIgnoreCase("subject"))subject=v.getString("value");}
 ingest(c,subject+"\n"+m.optString("snippet"),m.getLong("internalDate"));p.edit().putBoolean("msg."+id,true).apply();}
 p.edit().putString("state","Gmail • "+LocalDateTime.now().withNano(0)).apply();}
 catch(Exception e){p.edit().putString("state","Gmail • Kiểm tra mạng và hạn token").apply();}}
 Future<?> running;static ExecutorService pool=Executors.newSingleThreadExecutor();
 public boolean onStartJob(JobParameters j){running=pool.submit(()->{try{tick(this);}finally{jobFinished(j,false);}});return true;}
 public boolean onStopJob(JobParameters j){if(running!=null)running.cancel(true);return true;}
}
