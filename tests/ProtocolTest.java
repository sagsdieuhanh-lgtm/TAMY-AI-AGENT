package vn.tamy.agent;
import java.io.*;
import java.nio.charset.StandardCharsets;
class ProtocolTest {
 static Xiao with(byte[] data){Xiao x=new Xiao();x.in=new DataInputStream(new ByteArrayInputStream(data));x.out=new ByteArrayOutputStream();return x;}
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Xiao x=with(new byte[]{(byte)0x81,2,65,66});check(new String(x.readFrame().data,StandardCharsets.UTF_8).equals("AB"));
  x=with(new byte[]{1,1,65,(byte)0x89,1,42,(byte)0x80,1,66});check(new String(x.readFrame().data,StandardCharsets.UTF_8).equals("AB"));check(((ByteArrayOutputStream)x.out).toByteArray()[0]==(byte)0x8a);
  x=with(new byte[]{(byte)0x82,3,1,2,3});check(x.readFrame().op==2);
  x=with(new byte[]{(byte)0x81,(byte)0x80});try{x.readFrame();throw new AssertionError();}catch(IOException expected){}
  x=with(new byte[]{});x.send(2,new byte[]{1,2,3});byte[] f=((ByteArrayOutputStream)x.out).toByteArray();check(f[0]==(byte)0x82&&f[1]==(byte)0x83);for(int i=0;i<3;i++)check((byte)(f[6+i]^f[2+i])==i+1);
  System.out.println("PASS: text, binary, fragmented ping/pong, mask, malformed frame");
 }
}
