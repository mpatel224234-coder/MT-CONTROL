package com.mtcontrol.agent
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
object GroqClient{
 fun reply(apiKey:String,prompt:String,history:List<Pair<String,String>>):String{
  val messages=JSONArray()
  messages.put(JSONObject().put("role","system").put("content","You are BABU, a helpful Android personal voice assistant. Speak naturally in the user's language, especially Hindi and Hinglish. Keep spoken answers concise. Never claim you performed a phone action unless the app actually did it."))
  history.takeLast(10).forEach{(role,content)->if(role=="user"||role=="assistant")messages.put(JSONObject().put("role",role).put("content",content))}
  messages.put(JSONObject().put("role","user").put("content",prompt))
  val body=JSONObject().put("model","openai/gpt-oss-20b").put("messages",messages).put("temperature",0.6).put("max_completion_tokens",700)
  val conn=(URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply{
   requestMethod="POST";connectTimeout=20000;readTimeout=45000;doOutput=true
   setRequestProperty("Authorization","Bearer $apiKey");setRequestProperty("Content-Type","application/json")
  }
  return try{
   conn.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   val code=conn.responseCode
   val stream=if(code in 200..299)conn.inputStream else conn.errorStream
   val response=stream.bufferedReader().use{it.readText()}
   if(code !in 200..299)throw IllegalStateException("HTTP $code: "+JSONObject(response).optString("error","Request rejected"))
   JSONObject(response).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content").ifBlank{"AI returned an empty response."}
  }finally{conn.disconnect()}
 }
}