package com.mtcontrol.agent
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.*
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.speech.tts.TextToSpeech
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
 private var sr: SpeechRecognizer?=null
 private var tts: TextToSpeech?=null
 private lateinit var status:TextView
 private lateinit var output:TextView
 private var ready=false
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);tts=TextToSpeech(this,this);ui()
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS),41)
  if(intent?.getBooleanExtra("wake_detected",false)==true){output.text="Haan, boliye. BABU sun raha hai.";say(output.text.toString())}
 }
 private fun ui(){
  val root=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(28,38,28,24);setBackgroundColor(0xFF080D18.toInt())}
  val logo=TextView(this).apply{text="BABU";textSize=38f;gravity=Gravity.CENTER;setTextColor(0xFF73DFFF.toInt())}
  val tagline=TextView(this).apply{text="YOUR ANDROID VOICE ASSISTANT";textSize=11f;gravity=Gravity.CENTER;setTextColor(0xFF9AAEC5.toInt())}
  status=TextView(this).apply{text="Hybrid AI • Voice ready";gravity=Gravity.CENTER;setTextColor(0xFF9AAEC5.toInt());setPadding(0,30,0,16)}
  output=TextView(this).apply{text="Namaste! Main BABU hoon. Aap kya karwana chahte hain?";textSize=18f;gravity=Gravity.CENTER;setTextColor(-1);setPadding(12,24,12,24)}
  val talk=Button(this).apply{text="TALK TO BABU";setOnClickListener{listen()}}
  val wake=Button(this).apply{text="ENABLE HEY BABU";setOnClickListener{if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){startForegroundService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener starting…"}else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),41)}}
  val stop=Button(this).apply{text="STOP WAKE LISTENING";setOnClickListener{stopService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener stopped"}}
  listOf(logo,tagline,status,output,talk,wake,stop).forEach{root.addView(it,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply{bottomMargin=12})}
  setContentView(root)
 }
 private fun listen(){
  if(!SpeechRecognizer.isRecognitionAvailable(this)){output.text="Speech recognition service unavailable";return}
  sr?.destroy();sr=SpeechRecognizer.createSpeechRecognizer(this)
  sr?.setRecognitionListener(object:RecognitionListener{
   override fun onReadyForSpeech(p:Bundle?){status.text="Listening…"}
   override fun onBeginningOfSpeech(){};override fun onRmsChanged(v:Float){};override fun onBufferReceived(b:ByteArray?){};override fun onEndOfSpeech(){status.text="Thinking…"}
   override fun onError(e:Int){status.text="Voice input stopped. Try again."}
   override fun onResults(b:Bundle?){val q=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty();val a=AssistantCommands.reply(this@MainActivity,q);output.text="You: $q\n\n$a";say(a);status.text="Ready"}
   override fun onPartialResults(b:Bundle?){};override fun onEvent(t:Int,b:Bundle?){}
  })
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)}
  sr?.startListening(i)
 }
 private fun say(s:String){if(ready)tts?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"babu")}
 override fun onInit(code:Int){ready=code==TextToSpeech.SUCCESS;if(ready)tts?.setLanguage(Locale("hi","IN"))}
 override fun onDestroy(){sr?.destroy();tts?.shutdown();super.onDestroy()}
}