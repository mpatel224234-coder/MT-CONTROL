package com.mtcontrol.agent
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
object SecureKeyStore{
 private const val alias="babu_api_key_aes"
 private const val prefs="babu_secure_store"
 private const val entry="api_key"
 private fun key():SecretKey{
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (ks.getKey(alias,null) as? SecretKey)?.let{return it}
  val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
  gen.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 fun save(c:Context,value:String){
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
  val encrypted=cipher.doFinal(value.toByteArray(Charsets.UTF_8))
  val all=cipher.iv+encrypted
  c.getSharedPreferences(prefs,Context.MODE_PRIVATE).edit().putString(entry,Base64.encodeToString(all,Base64.NO_WRAP)).apply()
 }
 fun get(c:Context):String? {
  return try {
   val stored=c.getSharedPreferences(prefs,Context.MODE_PRIVATE).getString(entry,null) ?: return null
   val all=Base64.decode(stored,Base64.NO_WRAP)
   if(all.size<=12) return null
   val iv=all.copyOfRange(0,12);val body=all.copyOfRange(12,all.size)
   val cipher=Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
   String(cipher.doFinal(body),Charsets.UTF_8)
  } catch(e:Exception) { null }
 }
 fun clear(c:Context){c.getSharedPreferences(prefs,Context.MODE_PRIVATE).edit().remove(entry).apply()}
}