package vn.tamy.agent;

import android.content.Context;
import android.media.*;
import java.io.*;
import java.nio.*;
import java.util.concurrent.*;
import org.json.*;

/** One user-initiated audio session. Raw Opus packets over XiaoZhi WebSocket v1. */
final class VoiceSession implements Closeable {
 interface Events {void state(String s);void heard(String s);void reply(String s);void level(float f);void ended();}
 final Context context; final Events events; final Xiao ws=new Xiao();
 volatile boolean done, recording, finishRequested;
 volatile AudioRecord mic; volatile AudioTrack speaker;
 volatile Thread sender; long writtenFrames;
 VoiceSession(Context c,Events e){context=c.getApplicationContext();events=e;}
 void finish(){finishRequested=true;}
 public void close(){done=true;finishRequested=true;ws.close();AudioRecord r=mic;if(r!=null)try{r.stop();}catch(Exception ignored){}}
 void start(String addr,String dev,String client,String token){
 try{
  events.state("Đang kết nối XiaoZhi…");
  ws.connect(addr,dev,client,token);
  JSONObject hello=ws.receiveHello();String sid=hello.optString("session_id");
  JSONObject audio=hello.optJSONObject("audio_params");int rate=audio==null?24000:audio.optInt("sample_rate",24000);
  if(rate!=8000&&rate!=12000&&rate!=16000&&rate!=24000&&rate!=48000)throw new IOException("Unsupported sample rate");
  if(done||finishRequested)return;
  MediaCodec decoder=MediaCodec.createDecoderByType("audio/opus");
  try{
   MediaFormat fmt=MediaFormat.createAudioFormat("audio/opus",rate,1);
   ByteBuffer head=ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN);
   head.put("OpusHead".getBytes("US-ASCII")).put((byte)1).put((byte)1).putShort((short)0).putInt(rate).putShort((short)0).put((byte)0);
   head.flip();fmt.setByteBuffer("csd-0",head);fmt.setByteBuffer("csd-1",(ByteBuffer)ByteBuffer.allocate(8).order(ByteOrder.nativeOrder()).putLong(0).rewind());fmt.setByteBuffer("csd-2",(ByteBuffer)ByteBuffer.allocate(8).order(ByteOrder.nativeOrder()).putLong(80000000L).rewind());
   decoder.configure(fmt,null,null,0);decoder.start();
   int min=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
   speaker=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(Math.max(min,rate/2)).setTransferMode(AudioTrack.MODE_STREAM).build();
   speaker.play();
   sender=new Thread(()->capture(sid),"tamy-opus-upload");sender.start();
   long pts=0;
   while(!done){
    Xiao.Frame f=ws.readFrame();
    if(f.op==2){int idx=decoder.dequeueInputBuffer(100000);if(idx<0)throw new IOException("Decoder busy");ByteBuffer b=decoder.getInputBuffer(idx);b.clear();b.put(f.data);decoder.queueInputBuffer(idx,0,f.data.length,pts,0);pts+=20000;drain(decoder);continue;}
    if(f.op!=1)continue;
    JSONObject j=new JSONObject(new String(f.data,"UTF-8"));String type=j.optString("type"),state=j.optString("state");
    if(type.equals("mcp")){JSONObject q=j.optJSONObject("payload");if(q!=null){JSONObject response=Tools.handle(context,q);if(response!=null)ws.json(new JSONObject().put("type","mcp").put("session_id",sid).put("payload",response));}}
    if(type.equals("stt"))events.heard(j.optString("text"));
    if(type.equals("tts")&&state.equals("start")){finish();events.state("Tamy đang trả lời…");}
    if(type.equals("tts")&&state.equals("sentence_start"))events.reply(j.optString("text"));
    if(type.equals("tts")&&state.equals("stop")){for(int i=0;i<8&&!done;i++)drain(decoder);long end=SystemClockNow()+4000;while(!done&&(speaker.getPlaybackHeadPosition()&0xffffffffL)<writtenFrames&&SystemClockNow()<end)Thread.sleep(20);break;}
    if(type.equals("text"))events.reply(j.optString("text"));
   }
  }finally{try{decoder.stop();}catch(Exception ignored){}decoder.release();}
 }catch(Exception e){if(!done)events.state("Không hoàn thành phiên âm thanh. Kiểm tra mạng, XiaoZhi và hỗ trợ Opus trên máy.");}
 finally{close();if(sender!=null)try{sender.join(1500);}catch(InterruptedException ignored){}AudioTrack a=speaker;if(a!=null)try{a.stop();a.release();}catch(Exception ignored){}events.ended();}
 }
 private void drain(MediaCodec codec)throws Exception{
  MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
  for(int i=0;i<12&&!done;i++){int idx=codec.dequeueOutputBuffer(info,2000);if(idx<0){if(idx==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED)continue;break;}ByteBuffer b=codec.getOutputBuffer(idx);if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){b.position(info.offset);b.limit(info.offset+info.size);while(b.hasRemaining()&&!done){int n=speaker.write(b,b.remaining(),AudioTrack.WRITE_BLOCKING);if(n<=0)throw new IOException("AudioTrack");writtenFrames+=n/2;}}codec.releaseOutputBuffer(idx,false);}
 }
 private void capture(String sid){
  MediaCodec enc=null;AudioRecord record=null;
  try{
   enc=MediaCodec.createEncoderByType("audio/opus");MediaFormat fmt=MediaFormat.createAudioFormat("audio/opus",16000,1);fmt.setInteger(MediaFormat.KEY_BIT_RATE,24000);fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,640);
   enc.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);enc.start();
   int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
   record=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,640*8));mic=record;
   if(record.getState()!=AudioRecord.STATE_INITIALIZED||done)throw new IOException("Microphone unavailable");
   ws.json(new JSONObject().put("type","listen").put("session_id",sid).put("state","start").put("mode","manual"));
   record.startRecording();recording=true;events.state("Đang nghe • chạm để gửi");
   byte[] pcm=new byte[640];long pts=0,end=SystemClockNow()+45000;
   while(!done&&!finishRequested&&SystemClockNow()<end){
    int n=record.read(pcm,0,pcm.length);if(n<=0)throw new IOException("Microphone read");
    int idx=enc.dequeueInputBuffer(100000);if(idx<0)throw new IOException("Encoder busy");
    ByteBuffer b=enc.getInputBuffer(idx);b.clear();b.put(pcm,0,n);enc.queueInputBuffer(idx,0,n,pts,0);pts+=1000000L*n/32000;
    float peak=0;for(int i=0;i+1<n;i+=2)peak=Math.max(peak,Math.abs((short)((pcm[i]&255)|(pcm[i+1]<<8)))/32768f);events.level(peak);upload(enc,0);
   }
   if(!done){int idx=enc.dequeueInputBuffer(200000);if(idx>=0)enc.queueInputBuffer(idx,0,0,pts,MediaCodec.BUFFER_FLAG_END_OF_STREAM);for(int i=0;i<20&&!done;i++)if(upload(enc,10000))break;ws.json(new JSONObject().put("type","listen").put("session_id",sid).put("state","stop"));events.state("Đang suy nghĩ…");}
  }catch(Exception e){if(!done){events.state("Thiết bị chưa ghi hoặc mã hóa Opus được.");close();}}
  finally{recording=false;mic=null;if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();}if(enc!=null){try{enc.stop();}catch(Exception ignored){}enc.release();}}
 }
 private boolean upload(MediaCodec codec,long wait)throws Exception{MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();for(int i=0;i<12;i++){int idx=codec.dequeueOutputBuffer(info,wait);if(idx<0){if(idx==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED)continue;break;}ByteBuffer b=codec.getOutputBuffer(idx);if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){byte[] data=new byte[info.size];b.position(info.offset);b.get(data);ws.send(2,data);}codec.releaseOutputBuffer(idx,false);if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)return true;}return false;}
 static long SystemClockNow(){return android.os.SystemClock.elapsedRealtime();}
}
