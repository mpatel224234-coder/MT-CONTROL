package com.mtcontrol.agent
import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
class WakeWordService:Service(){
 private var recognizer:SpeechRecognizer?=null
 private val handler=Handler(Looper.getMainLooper())
 private var stopped=false
 private val channel="babu_wake"
 override fun onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel,"BABU wake phrase",NotificationManager.IMPORTANCE_LOW));startForeground(701,notice("Listening for Hey Babu"));listen()}
 private fun listen(){if(stopped)return
  if(!SpeechRecognizer.isRecognitionAvailable(this)){stopSelf();return}
  try{
   recognizer?.destroy()
   recognizer=if(Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this))SpeechRecognizer.createOnDeviceSpeechRecognizer(this) else SpeechRecognizer.createSpeechRecognizer(this)
   recognizer?.setRecognitionListener(object:RecognitionListener{
    override fun onReadyForSpeech(p:Bundle?){}
    override fun onBeginningOfSpeech(){};override fun onRmsChanged(v:Float){};override fun onBufferReceived(b:ByteArray?){};override fun onEndOfSpeech(){}
    override fun onError(e:Int){if(!stopped)handler.postDelayed({listen()},1200)}
    override fun onResults(b:Bundle?){checkPhrase(b);if(!stopped)handler.postDelayed({listen()},800)}
    override fun onPartialResults(b:Bundle?){checkPhrase(b)}
    override fun onEvent(t:Int,b:Bundle?){}
   })
   val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-IN");putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)}
   recognizer?.startListening(i)
  }catch(e:Exception){stopSelf()}
 }
 private fun checkPhrase(b:Bundle?){val list=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?:return
  if(list.any{val s=it.lowercase();s.contains("hey babu")||s.contains("हे बाबू")}){
   stopped=true;recognizer?.cancel()
   val i=Intent(this,MainActivity::class.java).apply{flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP;putExtra("wake_detected",true)}
   val p=PendingIntent.getActivity(this,702,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val n=Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("BABU heard you").setContentText("Tap to open BABU").setContentIntent(p).setAutoCancel(true).build()
   getSystemService(NotificationManager::class.java).notify(702,n);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()
  }
 }
 private fun notice(s:String)=Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("BABU voice assistant").setContentText(s).setOngoing(true).build()
 override fun onStartCommand(i:Intent?,f:Int,id:Int)=START_STICKY
 override fun onDestroy(){stopped=true;handler.removeCallbacksAndMessages(null);recognizer?.destroy();super.onDestroy()}
 override fun onBind(i:Intent?):IBinder?=null
}