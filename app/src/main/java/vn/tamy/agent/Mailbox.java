package vn.tamy.agent;
import android.service.notification.*;import android.os.*;import android.app.*;
public class Mailbox extends NotificationListenerService {
 public void onNotificationPosted(StatusBarNotification sb){
 if(!"com.google.android.gm".equals(sb.getPackageName())||!Watch.p(this).getBoolean("listen",false))return;
 Notification n=sb.getNotification();if((n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;Bundle b=n.extras;
 String s=String.valueOf(b.getCharSequence(Notification.EXTRA_BIG_TEXT,b.getCharSequence(Notification.EXTRA_TEXT,"")));
 if(Logic.type(s).isEmpty())s=b.getCharSequence(Notification.EXTRA_TITLE,"")+" "+s;
 Watch.ingest(this,s,sb.getPostTime());}
}
