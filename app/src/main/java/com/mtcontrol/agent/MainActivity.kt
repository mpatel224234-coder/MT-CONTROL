package com.mtcontrol.agent
import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.app.role.RoleManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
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
 private val ink=Color.rgb(238,245,255)
 private val muted=Color.rgb(151,172,201)
 private val cyan=Color.rgb(112,220,255)
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=Color.rgb(7,12,26);window.navigationBarColor=Color.rgb(7,12,26);if(Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false;tts=TextToSpeech(this,this);ui()
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS),41)
  if(intent?.getBooleanExtra("wake_detected",false)==true || intent?.action==Intent.ACTION_ASSIST){output.text="BABU: Haan, boliye. Main sun raha hoon.";say("Haan, boliye. Main sun raha hoon.");listen()}
 }
 private fun panel():GradientDrawable=GradientDrawable().apply{shape=GradientDrawable.RECTANGLE;cornerRadius=26f;setColor(Color.argb(38,166,205,255));setStroke(1,Color.argb(65,178,220,255))}
 private fun buttonBg():GradientDrawable=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(Color.rgb(31,117,157),Color.rgb(67,85,166))).apply{cornerRadius=22f}
 private fun label(value:String,size:Float,color:Int=ink,bold:Boolean=false)=TextView(this).apply{text=value;textSize=size;setTextColor(color);if(bold)setTypeface(null,android.graphics.Typeface.BOLD)}
 private fun card(title:String,subtitle:String?=null):LinearLayout{
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(18,16,18,16);background=panel()}
  box.addView(label(title,15f,cyan,true))
  if(!subtitle.isNullOrBlank()){val sub=label(subtitle,11f,muted);sub.setPadding(0,4,0,10);box.addView(sub)}
  return box
 }
 private fun add(parent:LinearLayout,v:View, bottom:Int=0){parent.addView(v,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply{bottomMargin=bottom})}
 private fun action(text:String,click:()->Unit)=Button(this).apply{this.text=text;textSize=12f;isAllCaps=false;setTextColor(Color.WHITE);background=buttonBg();minHeight=48;setPadding(14,8,14,8);setOnClickListener{click()}}
 private fun ui(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(18,22,18,26);background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(7,12,27),Color.rgb(13,26,49),Color.rgb(23,23,55)))}
  val scroll=ScrollView(this).apply{clipToPadding=false;setPadding(0,0,0,10);addView(root)}
  val hero=card("BABU  ✦","YOUR PERSONAL ANDROID ASSISTANT")
  val logo=label("◉",34f,cyan,true).apply{gravity=Gravity.CENTER}
  hero.addView(logo)
  hero.addView(label("Talk naturally. Get things done.",13f,ink).apply{gravity=Gravity.CENTER;setPadding(0,4,0,10)})
  status=label("●  Online AI  •  Ready",12f,Color.rgb(129,231,194),true).apply{gravity=Gravity.CENTER;setPadding(0,6,0,0)}
  hero.addView(status)
  add(root,hero,14)
  val chat=card("LIVE CONVERSATION","Your messages and BABU replies appear here")
  output=label("Namaste! Main BABU hoon. Aap bol sakte hain ya type kar sakte hain.",16f,ink)
  output.setPadding(0,10,0,8);chat.addView(output)
  add(root,chat,14)
  val compose=card("MESSAGE BABU","Type in Hindi, Hinglish or English")
  input=EditText(this).apply{hint="Type a message…";setTextColor(ink);setHintTextColor(muted);textSize=15f;setPadding(14,12,14,12);minLines=1;maxLines=3;background=GradientDrawable().apply{cornerRadius=18f;setColor(Color.argb(32,5,12,28));setStroke(1,Color.argb(75,180,220,255))}}
  add(compose,input,10)
  add(compose,action("SEND MESSAGE  ➜"){val q=input.text.toString().trim();input.setText("");if(q.isNotEmpty())process(q)})
  add(root,compose,14)
  val voice=card("VOICE CONTROL","Speak to BABU or manage wake listening")
  add(voice,action("🎙  TALK TO BABU"){listen()},9)
  add(voice,action("ENABLE  “HEY BABU”"){if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){startForegroundService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener starting…"}else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),41)},9)
  add(voice,action("STOP WAKE LISTENING"){stopService(Intent(this@MainActivity,WakeWordService::class.java));status.text="Wake listener stopped"})
  add(root,voice,14)
  val ai=card("ONLINE AI","Cloud AI connection • Internet required for intelligent replies")
  add(ai,action(if(SecureKeyStore.get(this@MainActivity).isNullOrBlank())"CONNECT ONLINE AI" else "ONLINE AI CONNECTED  •  CHANGE KEY"){keyDialog()},9)
  add(ai,action("SET AS DEFAULT ANDROID ASSISTANT"){requestAssistantRole()})
  add(root,ai,14)
  val footer=label("BABU  •  Designed for your phone",10f,muted).apply{gravity=Gravity.CENTER;setPadding(0,6,0,8)}
  add(root,footer)
  setContentView(scroll)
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
  val field=EditText(this).apply{hint="Paste your API key here";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
  AlertDialog.Builder(this).setTitle("Connect online AI").setMessage("Key is encrypted on this phone. It is not saved in GitHub or inside the APK.").setView(field)
   .setPositiveButton("Save"){_,_->val k=field.text.toString().trim();if(k.length>15){SecureKeyStore.save(this,k);status.text="Online AI key saved securely";say("Online AI connected.")}else Toast.makeText(this,"Valid key enter karein",Toast.LENGTH_SHORT).show()}
   .setNegativeButton("Cancel",null).setNeutralButton("Remove key"){_,_->SecureKeyStore.clear(this);status.text="Online AI disconnected"}.show()
 }
 private fun listen(){
  if(!SpeechRecognizer.isRecognitionAvailable(this)){output.text="Speech recognition service unavailable";return}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),41);return}
  sr?.destroy();sr=SpeechRecognizer.createSpeechRecognizer(this)
  sr?.setRecognitionListener(object:RecognitionListener{
   override fun onReadyForSpeech(p:Bundle?){status.text="●  Listening…"}
   override fun onBeginningOfSpeech(){};override fun onRmsChanged(v:Float){};override fun onBufferReceived(b:ByteArray?){};override fun onEndOfSpeech(){status.text="Processing…"}
   override fun onError(e:Int){status.text="Voice input stopped. Tap to retry."}
   override fun onResults(b:Bundle?){val q=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty();if(q.isNotBlank())process(q)}
   override fun onPartialResults(b:Bundle?){};override fun onEvent(t:Int,b:Bundle?){}
  })
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)}
  sr?.startListening(i)
 }
 private fun process(q:String){
  output.text="YOU  •  $q";status.text="Thinking…"
  worker.execute{
   val local=AssistantCommands.tryCommand(this,q)
   val answer=if(local!=null)local else {
    val key=SecureKeyStore.get(this)
    if(key.isNullOrBlank())"Online AI connect karne ke liye CONNECT ONLINE AI dabakar apni API key save karein. Offline basic commands abhi bhi kaam karte hain."
    else try{GroqClient.reply(key,q,ChatMemory.load(this))}catch(e:Exception){"Online AI error: "+(e.message?: "Connection failed")}
   }
   ChatMemory.add(this,"user",q);ChatMemory.add(this,"assistant",answer)
   ui.post{output.text="YOU  •  $q\n\nBABU  ✦  $answer";status.text=if(answer.startsWith("Online AI error"))"Online connection issue" else "●  Online AI • Ready";say(answer)}
  }
 }
 private fun say(s:String){if(ready)tts?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"babu")}
 override fun onInit(code:Int){ready=code==TextToSpeech.SUCCESS;if(ready)tts?.setLanguage(Locale("hi","IN"))}
 override fun onDestroy(){sr?.destroy();tts?.shutdown();worker.shutdownNow();super.onDestroy()}
}