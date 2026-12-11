package com.mtcontrol.agent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
object AssistantCommands{
 fun tryCommand(c:Context,raw:String):String?{
  val q=raw.trim().lowercase(Locale.ROOT)
  return when{
   q.contains("time")||q.contains("समय")||q.contains("kitne baje")->"Abhi "+SimpleDateFormat("hh:mm a",Locale.getDefault()).format(Date())+" ho rahe hain."
   q.contains("date")||q.contains("तारीख")||q.contains("tarikh")->"Aaj "+SimpleDateFormat("dd MMMM yyyy",Locale("hi","IN")).format(Date())+" hai."
   q=="wifi"||q.contains("wifi settings")->open(c,Settings.ACTION_WIFI_SETTINGS,"Wi-Fi settings khol raha hoon.")
   q=="bluetooth"||q.contains("bluetooth settings")->open(c,Settings.ACTION_BLUETOOTH_SETTINGS,"Bluetooth settings khol raha hoon.")
   q=="settings"||q.contains("open settings")->open(c,Settings.ACTION_SETTINGS,"Settings khol raha hoon.")
   q.contains("open camera")||q=="camera"->open(c,"android.media.action.IMAGE_CAPTURE","Camera khol raha hoon.")
   q.startsWith("call ")||q.startsWith("dial ")->dial(c,raw.substringAfter(' ').trim())
   q.startsWith("search ")||q.startsWith("google ")->search(c,raw.substringAfter(' ').trim())
   q.startsWith("open ")->openApp(c,raw.substringAfter(' ').trim())
   else->null
  }
 }
 private fun openApp(c:Context,name:String):String{
  if(name.isBlank())return "Kaunsa app kholna hai?"
  val pm=c.packageManager
  val apps=pm.getInstalledApplications(0)
  val target=name.trim().lowercase(Locale.ROOT)
  val match=apps.firstOrNull{pm.getLaunchIntentForPackage(it.packageName)!=null && pm.getApplicationLabel(it).toString().trim().lowercase(Locale.ROOT)==target}
   ?: apps.firstOrNull{pm.getLaunchIntentForPackage(it.packageName)!=null && pm.getApplicationLabel(it).toString().trim().lowercase(Locale.ROOT).contains(target)}
  if(match!=null){val label=pm.getApplicationLabel(match).toString();return start(c,pm.getLaunchIntentForPackage(match.packageName)!!,"$label khol raha hoon.")}
  return "Phone mein $name naam ka matching app nahi mila."
 }
 private fun dial(c:Context,number:String):String{
  val clean=number.filter{it.isDigit()||it=='+'}
  if(clean.length<3)return "Number clear nahi mila. Number dobara boliye."
  return open(c,Intent(Intent.ACTION_DIAL,Uri.parse("tel:$clean")),"Dialer khol raha hoon. Call karne se pehle number check kar lena.")
 }
 private fun search(c:Context,query:String):String{
  if(query.isBlank())return "Kya search karna hai?"
  return open(c,Intent(Intent.ACTION_WEB_SEARCH).putExtra("query",query),"Search khol raha hoon.")
 }
 private fun open(c:Context,action:String,message:String)=open(c,Intent(action),message)
 private fun open(c:Context,i:Intent,message:String):String=start(c,i,message)
 private fun start(c:Context,i:Intent,m:String):String=try{i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(i);m}catch(e:Exception){"Android ne is action ko allow nahi kiya."}
}