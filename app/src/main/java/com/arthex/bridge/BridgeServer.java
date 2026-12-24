package com.arthex.bridge;
import fi.iki.elonen.NanoHTTPD;
import org.json.*;
import java.util.*;
import java.util.concurrent.Semaphore;
final class BridgeServer extends NanoHTTPD {
    private final Vault vault; private final Upstox client; private final Semaphore limit=new Semaphore(1);
    private static final String[] TOOLS={"market_quotes","option_contracts","option_chain","daily_history","historical_minutes","intraday_5m","intraday_candles","news","company_profile","income_statement","corporate_actions","market_status","market_timings","market_holidays","paper_status","research_snapshot","agent_status"};
    BridgeServer(Vault v){super("127.0.0.1",8765);vault=v;client=new Upstox(v);}
    static JSONObject schema(String tool)throws JSONException{
        JSONObject p=new JSONObject();JSONArray r=new JSONArray();
        if(tool.equals("market_quotes")||tool.equals("news")){p.put("instrument_keys",new JSONObject().put("type","string").put("description","Comma-separated NSE instrument keys; news max 30 equities"));r.put("instrument_keys");}
        if(Arrays.asList("option_contracts","option_chain","daily_history","historical_minutes","intraday_5m","intraday_candles","company_profile","income_statement","corporate_actions").contains(tool)){p.put("instrument_key",new JSONObject().put("type","string"));r.put("instrument_key");}
        if(tool.equals("option_contracts")||tool.equals("option_chain")){p.put("expiry_date",new JSONObject().put("type","string").put("description","YYYY-MM-DD"));if(tool.equals("option_chain"))r.put("expiry_date");}
        if(tool.equals("historical_minutes")){p.put("interval",new JSONObject().put("type","string").put("enum",new JSONArray(Arrays.asList("3","5","10"))));p.put("from_date",new JSONObject().put("type","string"));p.put("to_date",new JSONObject().put("type","string"));r.put("interval");r.put("from_date");r.put("to_date");}
        if(tool.equals("daily_history")){p.put("from_date",new JSONObject().put("type","string"));p.put("to_date",new JSONObject().put("type","string"));r.put("from_date");r.put("to_date");}
        if(tool.equals("intraday_candles"))p.put("interval",new JSONObject().put("type","string").put("enum",new JSONArray(Arrays.asList("1minute","30minute"))));
        if(tool.equals("market_timings")){p.put("date",new JSONObject().put("type","string"));r.put("date");}
        return new JSONObject().put("type","object").put("properties",p).put("required",r).put("additionalProperties",false);
    }
    private Response reply(Response.Status status,JSONObject j){Response r=newFixedLengthResponse(status,"application/json",j.toString());r.addHeader("Cache-Control","no-store");r.addHeader("X-Content-Type-Options","nosniff");return r;}
    private Response error(Response.Status s,String message){try{return reply(s,new JSONObject().put("error",message));}catch(Exception e){return newFixedLengthResponse(s,"application/json","{} ");}}
    private JSONObject rpc(Object id,Object result)throws JSONException{return new JSONObject().put("jsonrpc","2.0").put("id",id==null?JSONObject.NULL:id).put("result",result);}
    private JSONObject rpcError(Object id,int code,String msg)throws JSONException{return new JSONObject().put("jsonrpc","2.0").put("id",id==null?JSONObject.NULL:id).put("error",new JSONObject().put("code",code).put("message",msg));}
    @Override public Response serve(IHTTPSession s){
        try{
            String host=s.getHeaders().get("host");if(!("127.0.0.1:8765".equals(host)||"localhost:8765".equalsIgnoreCase(host)))return error(Response.Status.FORBIDDEN,"Loopback Host required");
            if(s.getHeaders().containsKey("transfer-encoding"))return error(Response.Status.BAD_REQUEST,"Transfer encoding not allowed");
            if(s.getHeaders().containsKey("origin"))return error(Response.Status.FORBIDDEN,"Browser origin not allowed");
            if(!Routes.auth(s.getHeaders().get("authorization"),vault.bridgeKey()))return error(Response.Status.UNAUTHORIZED,"Authentication required");
            if(s.getMethod()==Method.GET&&s.getUri().equals("/health"))return reply(Response.Status.OK,new JSONObject().put("status","running").put("mode","read_only").put("time_ist",Upstox.now()));
            if(!s.getUri().equals("/mcp"))return error(Response.Status.NOT_FOUND,"Unknown endpoint");
            if(s.getMethod()!=Method.POST)return error(Response.Status.METHOD_NOT_ALLOWED,"POST only; stateless JSON MCP");
            String type=s.getHeaders().get("content-type");if(type==null||!type.split(";",2)[0].trim().equalsIgnoreCase("application/json"))return error(Response.Status.BAD_REQUEST,"JSON content type required");
            String len=s.getHeaders().get("content-length");if(len==null||Long.parseLong(len)>32768||Long.parseLong(len)<1)return error(Response.Status.BAD_REQUEST,"Invalid body size");
            if(!limit.tryAcquire())return error(Response.Status.SERVICE_UNAVAILABLE,"Busy; retry later");
            try{
                Map<String,String> body=new HashMap<>();s.parseBody(body);JSONObject j=new JSONObject(body.getOrDefault("postData",""));Object id=j.opt("id");String method=j.optString("method");JSONObject params=j.optJSONObject("params");if(params==null)params=new JSONObject();
                if(!"2.0".equals(j.optString("jsonrpc")))return reply(Response.Status.OK,rpcError(id,-32600,"Invalid JSON-RPC"));
                if(id==null&&method.startsWith("notifications/"))return newFixedLengthResponse(Response.Status.ACCEPTED,"text/plain","");
                JSONObject result;
                switch(method){
                    case "initialize": String requested=params.optString("protocolVersion");String version=Arrays.asList("2025-03-26","2025-06-18","2025-11-25").contains(requested)?requested:"2025-03-26";result=new JSONObject().put("protocolVersion",version).put("capabilities",new JSONObject().put("tools",new JSONObject())).put("serverInfo",new JSONObject().put("name","arthex-mobile-bridge").put("version","0.4.0-dev.4"));break;
                    case "ping":result=new JSONObject();break;
                    case "tools/list":JSONArray list=new JSONArray();for(String t:TOOLS)list.put(new JSONObject().put("name",t).put("description",(t.equals("paper_status")||t.equals("research_snapshot"))?"Local read-only research export; cached scanner snapshots are not live.":"Read-only Upstox "+t+". Check provider timestamps and exchange calendar; not a trade approval.").put("inputSchema",schema(t)).put("annotations",new JSONObject().put("readOnlyHint",true).put("openWorldHint",true)));result=new JSONObject().put("tools",list);break;
                    case "tools/call":String tool=params.getString("name");if(!Arrays.asList(TOOLS).contains(tool))return reply(Response.Status.OK,rpcError(id,-32602,"Unknown tool"));JSONObject arg=params.optJSONObject("arguments");Map<String,String> a=new HashMap<>();if(arg!=null){Iterator<String> ks=arg.keys();while(ks.hasNext()){String k=ks.next();if(!schema(tool).getJSONObject("properties").has(k))throw new IllegalArgumentException("Unexpected argument");Object value=arg.get(k);if(!(value instanceof String))throw new IllegalArgumentException("String parameters only");a.put(k,(String)value);}}
                        try{JSONObject data;if(tool.equals("paper_status")||tool.equals("research_snapshot")||tool.equals("agent_status")){if(!a.isEmpty())throw new IllegalArgumentException("No arguments permitted");data=new JSONObject().put("ok",true).put("data",tool.equals("paper_status")?ResearchExports.paper(vault.context()):tool.equals("agent_status")?ResearchExports.agents(vault.context()):ResearchExports.scan(vault.context()));}else data=client.request(tool,a);result=new JSONObject().put("content",new JSONArray().put(new JSONObject().put("type","text").put("text",data.toString()))).put("isError",!data.optBoolean("ok"));}catch(Exception e){result=new JSONObject().put("content",new JSONArray().put(new JSONObject().put("type","text").put("text","Request failed: "+e.getClass().getSimpleName()+". No validated data."))).put("isError",true);}break;
                    default:return reply(Response.Status.OK,rpcError(id,-32601,"Method not found"));
                }return reply(Response.Status.OK,rpc(id,result));
            }finally{limit.release();}
        }catch(Exception e){return error(Response.Status.BAD_REQUEST,"Request rejected");}
    }
}

