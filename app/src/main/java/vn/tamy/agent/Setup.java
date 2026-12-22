package vn.tamy.agent;
import java.util.*;
class Setup{
 static String device(){String s=UUID.randomUUID().toString().replace("-","");StringBuilder b=new StringBuilder("02");for(int i=0;i<10;i+=2)b.append(":").append(s.substring(i,i+2));return b.toString();}
 static String summary(String s){
 List<String> lines=new ArrayList<>();Set<String> seen=new HashSet<>();
 for(String a:s.split("[\\r\\n]+|(?<=[.!?])\\s+")){a=a.trim();if(!a.isEmpty()&&seen.add(a))lines.add(a);}
 if(lines.isEmpty())return "Hãy dán nội dung vào mục Đọc.";
 String first=lines.remove(0);lines.sort(Comparator.comparingInt(a->Logic.norm(a).matches(".*(han |truoc |deadline|sta |std |eta |etd |yeu cau|thay doi|cap nhat|read & sign|vj[0-9]).*")?0:1));
 lines.add(0,first);StringBuilder b=new StringBuilder("Trích ý trên máy");for(String a:lines.subList(0,Math.min(5,lines.size())))b.append("\n• ").append(a.length()>300?a.substring(0,300)+"…":a);return b.toString();}
}
