package com.mtcontrol.agent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
object AssistantCommands{
 fun tryCommand(c:Context,raw:String):String?{val q=raw.lowercase(Locale.ROOT);return when{
 q.contains("time")||q.contains("समय")||q.contains("kitne baje")->"Abhi "+SimpleDateFormat("hh:mm a",Locale.getDefault()).format(Date())+" ho rahe hain."
 q.contains("date")||q.contains("तारीख")||q.contains("tarikh")->"Aaj "+SimpleDateFormat("dd MMMM yyyy",Locale("hi","IN")).format(Date())+" hai."
 q=="wifi"||q.contains("wifi settings")->open(c,Settings.ACTION_WIFI_SETTINGS,"Wi-Fi settings khol raha hoon.")
 q=="bluetooth"||q.contains("bluetooth settings")->open(c,Settings.ACTION_BLUETOOTH_SETTINGS,"Bluetooth settings khol raha hoon.")
 q=="settings"||q.contains("open settings")->open(c,Settings.ACTION_SETTINGS,"Settings khol raha hoon.")
 q.contains("open camera")||q=="camera"->open(c,"android.media.action.IMAGE_CAPTURE","Camera khol raha hoon.")
 q.contains("open youtube")->app(c,"com.google.android.youtube")
 q.contains("open whatsapp")->app(c,"com.whatsapp")
 q.contains("open chrome")->app(c,"com.android.chrome")
 else->null
 }}
 private fun app(c:Context,p:String):String{val i=c.packageManager.getLaunchIntentForPackage(p)?:return "Yeh app install nahi mila.";return start(c,i,"App khol raha hoon.")}
 private fun open(c:Context,a:String,m:String)=start(c,Intent(a),m)
 private fun start(c:Context,i:Intent,m:String):String=try{i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(i);m}catch(e:Exception){"Android ne is action ko allow nahi kiya."}
}