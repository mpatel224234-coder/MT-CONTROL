package com.mtcontrol.agent
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
object ChatMemory{
 private const val prefs="babu_memory"
 private const val key="turns"
 @Synchronized fun load(c:Context):List<Pair<String,String>>{
  val raw=c.getSharedPreferences(prefs,Context.MODE_PRIVATE).getString(key,"[]")?: "[]"
  val arr=JSONArray(raw);val out= mutableListOf<Pair<String,String>>()
  for(i in 0 until arr.length()){val o=arr.getJSONObject(i);out.add(o.optString("role") to o.optString("content"))}
  return out
 }
 @Synchronized fun add(c:Context,role:String,content:String){
  val old=load(c).toMutableList();old.add(role to content)
  while(old.size>12)old.removeAt(0)
  val arr=JSONArray();old.forEach{(r,t)->arr.put(JSONObject().put("role",r).put("content",t))}
  c.getSharedPreferences(prefs,Context.MODE_PRIVATE).edit().putString(key,arr.toString()).apply()
 }
}