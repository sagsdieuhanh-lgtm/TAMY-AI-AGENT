package vn.tamy.agent;
import android.content.Context;
import java.time.*;import java.util.*;import org.json.*;
final class Tools {
 static JSONObject handle(Context c,JSONObject q)throws Exception{
  String method=q.optString("method"); if(!q.has("id"))return null;
  JSONObject r=new JSONObject().put("jsonrpc","2.0").put("id",q.get("id"));
  JSONObject result=new JSONObject();
  switch(method){
   case "initialize": result.put("protocolVersion",q.optJSONObject("params")==null?"2024-11-05":q.optJSONObject("params").optString("protocolVersion","2024-11-05")).put("capabilities",new JSONObject().put("tools",new JSONObject())).put("serverInfo",new JSONObject().put("name","Tamy Android").put("version","2.0"));break;
   case "ping":break;
   case "tools/list":
    JSONArray a=new JSONArray();for(String[] tool:new String[][]{{"tamy.local_time","Local date and time in Vietnam"},{"tamy.pending_count","Counts of locally tracked pending flight updates and Read & Sign; no email content"}})a.put(new JSONObject().put("name",tool[0]).put("description",tool[1]).put("inputSchema",new JSONObject().put("type","object").put("properties",new JSONObject())));result.put("tools",a);break;
   case "tools/call":
    JSONObject params=q.optJSONObject("params");String name=params==null?"":params.optString("name");
    String answer;boolean err=false;
    if(name.equals("tamy.local_time"))answer=ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    else if(name.equals("tamy.pending_count")&&!Watch.p(c).getBoolean("shareCounts",false)){answer="The user has not authorized sharing local alert counts.";err=true;}else if(name.equals("tamy.pending_count")){int updates=0,rns=0;android.content.SharedPreferences p=Watch.p(c);for(Map.Entry<String,?> e:p.getAll().entrySet())if(e.getKey().startsWith("alert.")&&!p.getBoolean("done."+e.getKey(),false)){String s=String.valueOf(e.getValue());if(s.startsWith("UPDATE CXR"))updates++;else if(s.startsWith("READ & SIGN"))rns++;}answer="Locally tracked only, not a live inbox check. UPDATE CXR: "+updates+"; READ & SIGN: "+rns+". Signing is unavailable.";}
    else{answer="Tool unavailable";err=true;}
    result.put("content",new JSONArray().put(new JSONObject().put("type","text").put("text",answer))).put("isError",err);break;
   default:return r.put("error",new JSONObject().put("code",-32601).put("message","Method not found"));
  }
  return r.put("result",result);
 }
}
