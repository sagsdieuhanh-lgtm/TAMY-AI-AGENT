package vn.tamy.agent;
import java.net.*;import javax.net.ssl.*;import java.io.*;import java.util.*;import java.security.*;import org.json.*;import java.nio.charset.StandardCharsets;
class Xiao implements Closeable{
 volatile SSLSocket socket; volatile boolean stopped; SecureRandom random=new SecureRandom();
 DataInputStream in;OutputStream out;
 public void close(){stopped=true;try{socket.close();}catch(Exception ignored){}}
 String line()throws Exception{StringBuilder b=new StringBuilder();while(b.length()<8192){int c=in.readUnsignedByte();if(c==10)return b.toString().trim();b.append((char)c);}throw new IOException();}
 void connect(String addr,String id,String client,String token)throws Exception{
 URI u=URI.create(addr);if(!"wss".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||!(id+client+token).matches("[ -~]*"))throw new IOException();
 int port=u.getPort()<0?443:u.getPort();
 SSLSocketFactory sf=(SSLSocketFactory)SSLSocketFactory.getDefault();Socket raw=new Socket();raw.connect(new InetSocketAddress(u.getHost(),port),10000);
 if(stopped){raw.close();throw new EOFException();}socket=(SSLSocket)sf.createSocket(raw,u.getHost(),port,true);if(stopped){socket.close();throw new EOFException();}socket.setSoTimeout(90000);SSLParameters opts=socket.getSSLParameters();opts.setEndpointIdentificationAlgorithm("HTTPS");socket.setSSLParameters(opts);socket.startHandshake();
 in=new DataInputStream(socket.getInputStream());out=socket.getOutputStream();
 byte[] seed=new byte[16];random.nextBytes(seed);String key=Base64.getEncoder().encodeToString(seed);
 String path=u.getRawPath().isEmpty()?"/":u.getRawPath();if(u.getRawQuery()!=null)path+="?"+u.getRawQuery();
 String h="GET "+path+" HTTP/1.1\r\nHost: "+u.getHost()+":"+port+"\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: "+key+"\r\nSec-WebSocket-Version: 13\r\nProtocol-Version: 1\r\nDevice-Id: "+id+"\r\nClient-Id: "+client+"\r\n"+(token.isEmpty()?"":"Authorization: Bearer "+token+"\r\n")+"\r\n";
 out.write(h.getBytes("UTF-8"));out.flush();if(!line().startsWith("HTTP/1.1 101 "))throw new IOException();
 String expected=Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes("UTF-8")));boolean good=false;
 for(String s;!(s=line()).isEmpty();)if(s.toLowerCase(Locale.ROOT).startsWith("sec-websocket-accept:"))good=expected.equals(s.substring(s.indexOf(':')+1).trim());if(!good)throw new IOException();
 send(1,"{\"type\":\"hello\",\"version\":1,\"transport\":\"websocket\",\"features\":{\"mcp\":true},\"audio_params\":{\"format\":\"opus\",\"sample_rate\":16000,\"channels\":1,\"frame_duration\":20}}".getBytes("UTF-8"));
 }
 synchronized void send(int op,byte[] b)throws Exception{if(stopped||b.length>65535)throw new IOException();ByteArrayOutputStream buf=new ByteArrayOutputStream();buf.write(128|op);if(b.length<126)buf.write(128|b.length);else{buf.write(254);buf.write(b.length>>8);buf.write(b.length);}
 byte[] mask=new byte[4];random.nextBytes(mask);buf.write(mask);for(int i=0;i<b.length;i++)buf.write(b[i]^mask[i%4]);out.write(buf.toByteArray());out.flush();}
 static class Frame{final int op;final byte[] data;Frame(int o,byte[] b){op=o;data=b;}}
 void json(JSONObject j)throws Exception{send(1,j.toString().getBytes(StandardCharsets.UTF_8));}
 Frame readFrame()throws Exception{
  ByteArrayOutputStream fragments=null;int kind=0;
  while(!stopped){
   int f=in.readUnsignedByte(),op=f&15,n=in.readUnsignedByte();if((f&112)!=0||(n&128)!=0)throw new IOException("Invalid frame");
   long l=n==127?in.readLong():n==126?in.readUnsignedShort():n;
   if(l<0||l>1000000)throw new IOException("Frame too large");byte[] b=new byte[(int)l];in.readFully(b);
   if(op==8)throw new EOFException();if(op==9){send(10,b);continue;}if(op==10)continue;
   if(op==1||op==2){if(fragments!=null)throw new IOException("Unexpected frame");if((f&128)!=0)return new Frame(op,b);kind=op;fragments=new ByteArrayOutputStream();}
   else if(op!=0||fragments==null)throw new IOException("Unexpected opcode");
   if(fragments.size()+b.length>1000000)throw new IOException("Message too large");fragments.write(b);
   if((f&128)!=0)return new Frame(kind,fragments.toByteArray());
  }throw new EOFException();
 }
 JSONObject receiveHello()throws Exception{Frame f=readFrame();if(f.op!=1)throw new IOException("Expected hello");JSONObject j=new JSONObject(new String(f.data,StandardCharsets.UTF_8));if(!"hello".equals(j.optString("type"))||!"websocket".equals(j.optString("transport","websocket")))throw new IOException("Invalid hello");return j;}
 void hello()throws Exception{receiveHello();}
 boolean sent=false;
 String ask(String q,android.content.Context context)throws Exception{
  JSONObject h=receiveHello();String sid=h.optString("session_id");sent=true;
  json(new JSONObject().put("type","listen").put("state","detect").put("session_id",sid).put("text",q));
  StringBuilder answer=new StringBuilder();long end=System.currentTimeMillis()+90000;
  while(!stopped&&System.currentTimeMillis()<end){Frame f=readFrame();if(f.op!=1)continue;
   JSONObject j=new JSONObject(new String(f.data,StandardCharsets.UTF_8));String type=j.optString("type"),state=j.optString("state");
   if(type.equals("mcp")){JSONObject p=j.optJSONObject("payload");if(p!=null){JSONObject r=Tools.handle(context,p);if(r!=null)json(new JSONObject().put("type","mcp").put("session_id",sid).put("payload",r));}}
   if(type.equals("tts")&&state.equals("sentence_start"))answer.append(j.optString("text")).append(" ");
   if(type.equals("tts")&&state.equals("stop"))break;
   if(type.equals("text"))return j.getString("text");
  }if(answer.toString().trim().isEmpty())throw new IOException("No answer");return answer.toString().trim();
 }
}
