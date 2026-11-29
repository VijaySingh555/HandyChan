package app.changallery

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.text.Html
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.Executors
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

class MainActivity: Activity() {
 private val executor=Executors.newSingleThreadExecutor()
 private lateinit var root:LinearLayout
 private lateinit var status:TextView
 private lateinit var boardInput:EditText
 private var board="wg"
 private var posts=JSONArray()
 private var catalog=JSONArray()
 private var threadNo=0
 private val base="https://a.4cdn.org"
 private val imageBase="https://i.4cdn.org"
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState); showHome()}
 private fun setup(title:String){
  root=LinearLayout(this).apply{orientation=1;setBackgroundColor(Color.rgb(17,17,22))}
  val bar=TextView(this).apply{text=title;setTextColor(Color.WHITE);textSize=20f;setPadding(18,20,18,16);setBackgroundColor(Color.rgb(30,30,37))}
  root.addView(bar)
  status=TextView(this).apply{setTextColor(Color.LTGRAY);setPadding(14,8,14,8)}
  root.addView(status)
  val sc=ScrollView(this); sc.addView(root); setContentView(sc)
 }
 private fun button(text:String, action:()->Unit)=Button(this).apply{text;setText(text);setOnClickListener{action()}}
 private fun showHome(){
  setup("ðŸ–¼ Chan Gallery")
  val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;padding(12)}
  boardInput=EditText(this).apply{setText(board);hint="Board (e.g. wg)";setTextColor(Color.WHITE)}
  row.addView(boardInput,LinearLayout.LayoutParams(0,-2,1f))
  row.addView(button("Load"){board=boardInput.text.toString().trim().trim('/');loadCatalog()})
  root.addView(row)
  root.addView(button("Refresh"){loadCatalog()})
  status.text="Enter a board name and tap Load."
 }
 private fun loadCatalog(){
  board=boardInput.text.toString().trim().trim('/').ifBlank{"wg"}
  status.text="Loading /$board/ catalogâ€¦"
  executor.execute {try{
   val raw=get("$base/$board/catalog.json"); val arr=JSONArray(raw);val flat=JSONArray()
   for(i in 0 until arr.length()){val page=arr.getJSONObject(i);val th=page.optJSONArray("threads")?:continue;for(j in 0 until th.length())flat.put(th.getJSONObject(j))}
   catalog=flat;runOnUiThread{showThreads()}
  }catch(e:Exception){runOnUiThread{status.text="Failed: ${e.message}. Check connectivity/board."}}}
 }
 private fun showThreads(){
  setup("/$board/ threads")
  root.addView(button("â† Boards"){showHome()})
  val filter=EditText(this).apply{hint="Filter thread titles / text";setTextColor(Color.WHITE)}
  root.addView(filter)
  val list=LinearLayout(this).apply{orientation=1}
  root.addView(list)
  status.text="${catalog.length()} threads"
  fun fill(q:String=""){list.removeAllViews();for(i in 0 until catalog.length()){
   val t=catalog.getJSONObject(i);val sub=t.optString("sub");val com=Html.fromHtml(t.optString("com"),Html.FROM_HTML_MODE_LEGACY).toString()
   if(q.isNotEmpty()&&!sub.contains(q,true)&&!com.contains(q,true))continue
   val b=TextView(this).apply{setTextColor(Color.WHITE);textSize=16f;setPadding(14,14,14,14);text="${sub.ifBlank{"(no subject)"}}\n${t.optInt("images")} images Â· ${t.optInt("replies")} replies\n${com.take(170)}";setBackgroundColor(Color.rgb(36,36,43));setOnClickListener{openThread(t.optInt("no"))}}
   list.addView(b);val div=View(this).apply{setBackgroundColor(Color.DKGRAY)};list.addView(div,LinearLayout.LayoutParams(-1,1))
  }}
  fill();filter.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){fill(s.toString())};override fun afterTextChanged(s:android.text.Editable?) {}})
 }
 private fun openThread(no:Int){
  threadNo=no;status.text="Loading threadâ€¦"
  executor.execute{try{posts=JSONObject(get("$base/$board/thread/$no.json")).optJSONArray("posts")?:JSONArray();runOnUiThread{showPosts()}}catch(e:Exception){runOnUiThread{status.text="Thread load failed: ${e.message}"}}}
 }
 private fun showPosts(){
  setup("/$board/ #$threadNo")
  root.addView(button("â† Threads"){showThreads()})
  root.addView(button("Download thread images as ZIP"){downloadZip()})
  val col=LinearLayout(this).apply{orientation=1};root.addView(col)
  status.text="${posts.length()} posts"
  for(i in 0 until posts.length()){
   val p=posts.getJSONObject(i);val text=Html.fromHtml(p.optString("com"),Html.FROM_HTML_MODE_LEGACY).toString()
   val tv=TextView(this).apply{setTextColor(Color.WHITE);textSize=14f;setPadding(12,12,12,12);text="No.${p.optInt("no")} ${p.optString("name","Anonymous")}\n$text";setBackgroundColor(Color.rgb(35,35,42))}
   col.addView(tv)
   if(p.has("tim")&&p.has("ext")){
    val url="$imageBase/$board/${p.optLong("tim")}s.jpg"
    val info=TextView(this).apply{setTextColor(Color.LTGRAY);setPadding(10,6,10,10);text="${p.optString("filename")}${p.optString("ext")} Â· Tap to open original";setOnClickListener{openOriginal(p)}}
    col.addView(info)
   }
  }
 }
 private fun openOriginal(p:JSONObject){val url="$imageBase/$board/${p.optLong("tim")}${p.optString("ext")}";val intent=android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url));startActivity(intent)}
 private fun downloadZip(){
  status.text="Downloading imagesâ€¦"
  executor.execute{try{
   val dir=File(getExternalFilesDir(null),"albums");dir.mkdirs();val out=File(dir,"$board-$threadNo.zip");var count=0
   ZipOutputStream(FileOutputStream(out)).use{zip->
    for(i in 0 until posts.length()){
     val p=posts.getJSONObject(i);if(!p.has("tim")||!p.has("ext"))continue
     val url="$imageBase/$board/${p.optLong("tim")}${p.optString("ext")}"
     try{val conn=URL(url).openConnection() as HttpURLConnection;conn.setRequestProperty("User-Agent","ChanGallery/0.1");conn.connect();conn.inputStream.use{input->zip.putNextEntry(ZipEntry("${p.optString("filename")}${p.optString("ext")}"));input.copyTo(zip);zip.closeEntry()};conn.disconnect();count++}catch(_:Exception){}
    }
   }
   runOnUiThread{status.text="ZIP saved in app files: ${out.absolutePath} ($count images)"}
  }catch(e:Exception){runOnUiThread{status.text="ZIP error: ${e.message}"}}}
 }
 private fun get(url:String):String{val c=URL(url).openConnection() as HttpURLConnection;c.connectTimeout=15000;c.readTimeout=20000;c.setRequestProperty("User-Agent","ChanGallery/0.1");return c.inputStream.bufferedReader().use{it.readText()}}
 private fun LinearLayout.padding(p:Int){setPadding(p,p,p,p)}
}
