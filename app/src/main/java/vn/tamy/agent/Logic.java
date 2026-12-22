package vn.tamy.agent;
import java.util.*;import java.io.*;import java.util.zip.*;import java.text.*;import java.util.regex.*;import javax.xml.parsers.*;import org.xml.sax.*;import org.xml.sax.helpers.*;
class Logic {
 static String norm(String a){return Normalizer.normalize(a.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('đ','d').replaceAll("\\s+"," ").trim();}
 static String type(String a){String s=norm(a);if(s.matches(".*\\b(read\\s*(?:and|&|n|/)\\s*sign|r\\s*&\\s*s|rns|doc va ky)\\b.*"))return "READ & SIGN";
 if(s.matches(".*\\b(cxr|cam ranh)\\b.*")&&s.matches(".*(update|cap nhat|revised|thay doi|doi gio|doi tau).*")&&s.matches(".*(lich bay|flight|fpl|schedule).*"))return "UPDATE CXR";return "";}
 static String deadline(String s){Matcher m=Pattern.compile("(?:han|deadline|due|truoc)[^0-9]{0,22}(\\d{1,2}[./-]\\d{1,2}(?:[./-]\\d{2,4})?)(?:\\s+(\\d\\d?[:h]\\d\\d))?").matcher(norm(s));return m.find()?m.group(1)+(m.group(2)==null?"":" "+m.group(2)):"";}
 static List<String[]> read(InputStream input)throws Exception{
 Map<String,byte[]> parts=new HashMap<>();int total=0;
 try(ZipInputStream z=new ZipInputStream(input)){for(ZipEntry e;(e=z.getNextEntry())!=null;){String name=e.getName();if(!name.matches("xl/(sharedStrings|worksheets/sheet1).xml"))throwIfLarge(e);ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=z.read(buf))!=-1){if((total+=n)>32000000)throw new IOException();b.write(buf,0,n);}if(name.matches("xl/(sharedStrings|worksheets/sheet1).xml"))parts.put(name,b.toByteArray());}}
 List<String> dict=new ArrayList<>();List<String[]> rows=new ArrayList<>();
 for(String name:new String[]{"xl/sharedStrings.xml","xl/worksheets/sheet1.xml"}){
 byte[] bytes=parts.get(name);if(bytes==null)continue;
 SAXParserFactory factory=SAXParserFactory.newInstance();factory.setNamespaceAware(true);factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);factory.setFeature("http://xml.org/sax/features/external-general-entities",false);factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
 factory.newSAXParser().parse(new ByteArrayInputStream(bytes),new DefaultHandler(){
 public InputSource resolveEntity(String a,String b)throws SAXException{throw new SAXException();}
 String[] line;int col;String kind;StringBuilder val;boolean capture;
 public void startElement(String uri,String t,String q,Attributes a){
 if(t.equals("row"))line=new String[15];
 if(t.equals("si")||t.equals("c")){val=new StringBuilder();kind=a.getValue("t");if(t.equals("c")){String ref=a.getValue("r");col=ref!=null&&ref.matches("[A-O][0-9]+")?ref.charAt(0)-65:-1;}}
 capture=t.equals("v")||t.equals("t");}
 public void characters(char[] c,int a,int l){if(capture&&val!=null)val.append(c,a,l);}
 public void endElement(String uri,String t,String q){capture=false;if(t.equals("si"))dict.add(val.toString());if(t.equals("c")&&col>=0){String s=val.toString().trim();line[col]="s".equals(kind)?dict.get(Integer.parseInt(s)):s;}
 if(t.equals("row")&&("CXR".equals(line[6])||"CXR".equals(line[7])))rows.add(line);}
 });}if(rows.isEmpty())throw new IOException();return rows;}
 static void throwIfLarge(ZipEntry e)throws IOException{if(e.getSize()>32000000)throw new IOException();}
 static Map<String,String[]> flights(List<String[]> rows,String date){
 Map<String,String[]> map=new LinkedHashMap<>();for(String[] r:rows){if(r[0]==null||!(date.equals(r[0])||(date.substring(0,6)+date.substring(8)).equals(r[0])))continue;
 boolean dep="CXR".equals(r[6]);String f="VJ"+r[1].replaceAll("\\.0$|[ *]","").replaceFirst("^VJ","");String time=r[dep?8:9];if(time==null||!time.matches("\\d\\d:\\d\\d")||r[4]==null||map.containsKey(f))throw new IllegalArgumentException();
 map.put(f,new String[]{r[4].replace("-",""),r[6]+"-"+r[7],dep?"STD":"STA",time.replace(":",""),Objects.toString(r[dep?10:12],"").replace(":","")});}if(map.isEmpty())throw new IllegalArgumentException();return map;}
 static String mail(String date,Map<String,String[]> old,Map<String,String[]> now){
 Map<String,List<String>> regs=new LinkedHashMap<>();List<String> times=new ArrayList<>(),check=new ArrayList<>(),eta=new ArrayList<>();
 for(String f:now.keySet()){String[] a=old.get(f),b=now.get(f);if(a==null||!a[1].equals(b[1])){check.add(f+" "+b[1]+" "+b[2]+" "+b[3]+" (đối chiếu lịch cũ)");continue;}
 if(!a[0].equals(b[0]))regs.computeIfAbsent(b[0],k->new ArrayList<>()).add(f.substring(2));
 if(!a[3].equals(b[3]))times.add(f+" "+b[1]+" "+b[2]+" "+b[3]+" (cũ "+a[3]+").");
 if(!a[4].equals(b[4])&&!b[4].isEmpty())eta.add(f+" "+b[1]+" "+b[2]+" "+b[3]+"/"+b[2].replace('S','E')+" "+b[4]+".");}
 for(String f:old.keySet())if(!now.containsKey(f))check.add(f+" "+old.get(f)[1]+" chưa thấy trong lịch mới, cần xác nhận với hãng.");
 List<String> aircraft=new ArrayList<>();for(String r:regs.keySet())aircraft.add(r+"    VJ"+String.join("/",regs.get(r)));
 return "Kính gửi các Phòng/Ban và các Đơn vị liên quan,\n\nPhòng Điều hành SAGS - Cam Ranh xin triển khai cập nhật lịch bay dự kiến ngày "+date+" đến các Phòng/Ban và các đơn vị liên quan đang hoạt động tại Cảng Hàng không Quốc tế Cam Ranh.\n"+section("ĐỔI TÀU",aircraft)+section("ĐỔI GIỜ",times)+section("GIỜ DỰ KIẾN",eta)+section("CẦN XÁC NHẬN",check)+"\nPhòng Điều hành cập nhật kế hoạch khai thác để các đơn vị chủ động bố trí nguồn lực phục vụ phù hợp.\n\nMọi thay đổi phát sinh, vui lòng thông tin về Phòng Điều hành SAGS - Cam Ranh để kịp thời cập nhật và phối hợp xử lý.\n\nTrân trọng.";}
 static String section(String name,List<String> list){return list.isEmpty()?"":"\n"+name+"\n- "+String.join("\n- ",list)+"\n";}
}
