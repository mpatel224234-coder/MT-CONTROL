package com.mtcontrol.agent
import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.app.role.RoleManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
 private var sr:SpeechRecognizer?=null
 private var tts:TextToSpeech?=null
 private lateinit var status:TextView
 private lateinit var output:TextView
 private lateinit var input:EditText
 private val worker=Executors.newSingleThreadExecutor()
 private val ui=Handler(Looper.getMainLooper())
 private var ready=false
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);tts=TextToSpeech(this,this);ui()
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS),41)
  if(intent?.getBooleanExtra("wake_detected",false)==true || intent?.action==Intent.ACTION_ASSIST){output.text="BABU: Haan, boliye. Main sun raha hoon.";say("Haan, boliye. Main sun raha hoon.");listen()}
 }
 private fun ui(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;setPadding(22,28,22,20);setBackgroundColor(0xFF080D18.toInt())}
  val logo=TextView(this).apply{text="BABU";textSize=36f;gravity=Gravity.CENTER;setTextColor(0xFF73DFFF.toInt())}
  val tagline=TextView(this).apply{text="YOUR ANDROID VOICE ASSISTANT";textSize=10f;gravity=Gravity.CENTER;setTextColor(0xFF9AAEC5.toInt())}
  status=TextView(this).apply{text="Hybrid AI • Ready";gravity=Gravity.CENTER;setTextColor(0xFF9AAEC5.toInt());setPadding(0,20,0,10)}
  output=TextView(this).apply{text="Namaste! Main BABU hoon. Aap bol sakte hain ya type kar sakte hain.";textSize=17f;gravity=Gravity.CENTER;setTextColor(-1);setPadding(8,18,8,18)}
  input=EditText(this).apply{hint="Type a message…";setTextColor(-1);setHintTextColor(0xFF8494A8.toInt());setSingleLine(false);minLines=1;maxLines=3}
  val send=Button(this).apply{text="SEND";setOnClickListener{val q=input.text.toString().trim();input.setText("");if(q.isNotEmpty())process(q)}}
  val talk=Button(this).apply{text="🎙  TALK TO BABU";setOnClickListener{listen()}}
  val key=Button(this).apply{text=if(SecureKeyStore.get(this@MainActivity).isNullOrBlank())"CONNECT ONLINE AI" else "ONLINE AI CONNECTED • CHANGE KEY";setOnClickListener{keyDialog()}}
  val role=Button(this).apply{text="SET BABU AS DEFAULT ASSISTANT";setOnClickListener{requestAssistantRole()}}
  val wake=Button(this).apply{text="ENABLE HEY BABU";setOnClickListener{if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){startForegroundService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener starting…"}else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),41)}}
  val stop=Button(this).apply{text="STOP WAKE LISTENING";setOnClickListener{stopService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener stopped"}}
  listOf(logo,tagline,status,output,input,send,talk,key,role,wake,stop).forEach{root.addView(it,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply{bottomMargin=7})}
  setContentView(ScrollView(this).apply{addView(root)})
 }
 private fun requestAssistantRole(){
  if(Build.VERSION.SDK_INT<29){status.text="Default assistant selection is not available on this Android version.";return}
  val manager=getSystemService(RoleManager::class.java)
  if(!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)){status.text="Android assistant role is unavailable on this device.";return}
  if(manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)){status.text="BABU is already the default assistant.";return}
  startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),82)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==82)status.text=if(resultCode==RESULT_OK)"BABU selected as default assistant" else "Assistant role not changed"}
 private fun keyDialog(){
  val field=EditText(this).apply{hint="Paste your API key here";inputType= android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
  AlertDialog.Builder(this).setTitle("Connect online AI").setMessage("Key is encrypted on this phone. It is not saved in GitHub or inside the APK.").setView(field)
   .setPositiveButton("Save"){_,_->val k=field.text.toString().trim();if(k.length>15){SecureKeyStore.save(this,k);status.text="Online AI key saved securely";say("Online AI connected.")}else Toast.makeText(this,"Valid key enter karein",Toast.LENGTH_SHORT).show()}
   .setNegativeButton("Cancel",null).setNeutralButton("Remove key"){_,_->SecureKeyStore.clear(this);status.text="Online AI disconnected"}.show()
 }
 private fun listen(){
  if(!SpeechRecognizer.isRecognitionAvailable(this)){output.text="Speech recognition service unavailable";return}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),41);return}
  sr?.destroy();sr=SpeechRecognizer.createSpeechRecognizer(this)
  sr?.setRecognitionListener(object:RecognitionListener{
   override fun onReadyForSpeech(p:Bundle?){status.text="Listening…"}
   override fun onBeginningOfSpeech(){};override fun onRmsChanged(v:Float){};override fun onBufferReceived(b:ByteArray?){};override fun onEndOfSpeech(){status.text="Processing…"}
   override fun onError(e:Int){status.text="Voice input stopped. Tap to retry."}
   override fun onResults(b:Bundle?){val q=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty();if(q.isNotBlank())process(q)}
   override fun onPartialResults(b:Bundle?){};override fun onEvent(t:Int,b:Bundle?){}
  })
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)}
  sr?.startListening(i)
 }
 private fun process(q:String){
  output.text="You: $q";status.text="Thinking…"
  worker.execute{
   val local=AssistantCommands.tryCommand(this,q)
   val answer=if(local!=null)local else {
    val key=SecureKeyStore.get(this)
    if(key.isNullOrBlank())"Online AI connect karne ke liye CONNECT ONLINE AI dabakar apni API key save karein. Offline basic commands abhi bhi kaam karte hain."
    else try{GroqClient.reply(key,q,ChatMemory.load(this))}catch(e:Exception){"Online AI error: "+(e.message?: "Connection failed")}
   }
   ChatMemory.add(this,"user",q);ChatMemory.add(this,"assistant",answer)
   ui.post{output.text="You: $q\n\nBABU: $answer";status.text=if(answer.startsWith("Online AI error"))"Connection issue" else "Ready";say(answer)}
  }
 }
 private fun say(s:String){if(ready)tts?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"babu")}
 override fun onInit(code:Int){ready=code==TextToSpeech.SUCCESS;if(ready)tts?.setLanguage(Locale("hi","IN"))}
 override fun onDestroy(){sr?.destroy();tts?.shutdown();worker.shutdownNow();super.onDestroy()}
}