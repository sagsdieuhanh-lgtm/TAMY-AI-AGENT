package vn.tamy.agent;
import java.util.*;
class RegressionTest{
 static void check(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] a){
  String date="01/01/2027";Map<String,String[]> old=new LinkedHashMap<>(),now=new LinkedHashMap<>();
  old.put("VJ123",new String[]{"VNA001","SGN-CXR","STA","0900",""});
  now.put("VJ123",new String[]{"VNA002","SGN-CXR","STA","0910",""});
  old.put("VJ456",new String[]{"VNA001","CXR-SGN","STD","1000",""});
  String msg=Logic.mail(date,old,now);
  check(msg.contains("VNA002    VJ123"));check(msg.contains("0910 (cũ 0900)"));check(msg.contains("VJ456")&&!msg.contains("HỦY"));
  check(Logic.type("UPDATE lịch bay Cam Ranh").equals("UPDATE CXR"));check(Logic.type("Read & Sign").equals("READ & SIGN"));check(Logic.type("Tin khác").isEmpty());
  check(Logic.deadline("hạn 01/01/2027 15:00").equals("01/01/2027 15:00"));check(Setup.device().matches("02(:[0-9a-f]{2}){5}"));check(Setup.summary("A\nVJ123 STA 0910").contains("VJ123"));System.out.println("PASS: synthetic flight change, flags, deadline, ID, summary");
 }
}
