package vn.tamy.agent;
import org.json.*;import java.net.*;import java.io.*;import javax.net.ssl.*;
class Pairing{
 static JSONObject fetch(String id,String client)throws Exception{
 HttpsURLConnection c=(HttpsURLConnection)new URL("https://api.tenclass.net/xiaozhi/ota/").openConnection();
 try{
 c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestMethod("POST");c.setDoOutput(true);
 c.setRequestProperty("Device-Id",id);c.setRequestProperty("Client-Id",client);c.setRequestProperty("User-Agent","TamyAndroid/2.0");c.setRequestProperty("Activation-Version","1");c.setRequestProperty("Content-Type","application/json");
 JSONObject body=new JSONObject().put("version",2).put("mac_address",id).put("uuid",client).put("application",new JSONObject().put("name","TamyAndroid").put("version","2.0.0")).put("board",new JSONObject().put("type","android").put("mac",id));
 try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes("UTF-8"));}
 if(c.getResponseCode()!=200)throw new IOException();
 try(InputStream in=c.getInputStream()){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[2048];for(int n;(n=in.read(buf))>0;){out.write(buf,0,n);if(out.size()>131072)throw new IOException();}return new JSONObject(out.toString("UTF-8"));}
 }finally{c.disconnect();}}
 static boolean trusted(String url){URI u=URI.create(url);String host=u.getHost();return "wss".equals(u.getScheme())&&u.getUserInfo()==null&&host!=null&&(host.endsWith(".tenclass.net")||host.endsWith(".xiaozhi.me"));}
}
