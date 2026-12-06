package com.swipekeep.app

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BG=Color(0xFF0B0D12)
private val PANEL=Color(0xFF171B24)
private val MUTED=Color(0xFF929AAA)
private val MINT=Color(0xFF72E0B2)
private val ROSE=Color(0xFFFF7188)
private data class Media(val id:Long,val uri:android.net.Uri,val name:String,val date:Long,val video:Boolean)

class MainActivity:ComponentActivity(){
 private var access by mutableStateOf(false)
 private var denied by mutableStateOf(false)
 private fun perms()=if(Build.VERSION.SDK_INT>=33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
 private val request=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){ access=perms().all{ContextCompat.checkSelfPermission(this,it)==PackageManager.PERMISSION_GRANTED}; denied=!access }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  access=perms().all{ContextCompat.checkSelfPermission(this,it)==PackageManager.PERMISSION_GRANTED}
  setContent { MaterialTheme(colorScheme=darkColorScheme(background=BG,surface=PANEL,primary=MINT,secondary=ROSE)){ Surface(Modifier.fillMaxSize(),color=BG){ if(access) Gallery(::loadMedia) else Permission(denied){request.launch(perms())} } } }
 }
 private fun loadMedia():List<Media>{
  val out=mutableListOf<Media>()
  listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true).forEach{(uri,video)->
   val cols=arrayOf(MediaStore.MediaColumns._ID,MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.DATE_ADDED)
   contentResolver.query(uri,cols,null,null,"${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use{c->
    val idc=c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);val nc=c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);val dc=c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
    while(c.moveToNext()){val id=c.getLong(idc);out+=Media(id,ContentUris.withAppendedId(uri,id),c.getString(nc)?: "Media",c.getLong(dc),video)}
   }
  }
  return out.sortedByDescending{it.date}
 }
}

@Composable private fun Permission(denied:Boolean,grant:()->Unit){
 Column(Modifier.fillMaxSize().padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
  Icon(Icons.Rounded.PhotoLibrary,null,tint=MINT,modifier=Modifier.size(62.dp));Spacer(Modifier.height(20.dp))
  Text("Your gallery, under your control",fontSize=25.sp,fontWeight=FontWeight.Bold)
  Text("SwipeKeep reads photos and videos on this device. Nothing is uploaded.",color=MUTED)
  if(denied) Text("Allow media access in Android Settings, then try again.",color=ROSE)
  Spacer(Modifier.height(20.dp));Button(onClick=grant,modifier=Modifier.fillMaxWidth()){Text("Allow gallery access")}
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Gallery(load:()->List<Media>){
 var items by remember{mutableStateOf<List<Media>>(emptyList())};var index by remember{mutableIntStateOf(0)}
 var kept by remember{mutableIntStateOf(0)};var marked by remember{mutableStateOf(listOf<Media>())}
 var loading by remember{mutableStateOf(true)};var review by remember{mutableStateOf(false)}
 var last by remember{mutableStateOf<Pair<Boolean,Media>?>(null)}
 LaunchedEffect(Unit){items=load();loading=false}
 Column(Modifier.fillMaxSize().padding(18.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){
   Text("SWIPEKEEP",color=MINT,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
   Text("Make room for what matters.",fontSize=21.sp,fontWeight=FontWeight.Bold)
  };IconButton(onClick={review=true}){BadgedBox(badge={if(marked.isNotEmpty()) Badge{Text(marked.size.toString())}}){Icon(Icons.Rounded.DeleteSweep,"Review",tint=ROSE)}}}
  Spacer(Modifier.height(14.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Stat("REVIEWED",(kept+marked.size).toString(),Modifier.weight(1f));Stat("KEPT",kept.toString(),Modifier.weight(1f));Stat("TO REVIEW",marked.size.toString(),Modifier.weight(1f))}
  Spacer(Modifier.height(14.dp))
  when{
   loading->Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=MINT)}
   items.isEmpty()->Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("No photos or videos found.",color=MUTED)}
   index>=items.size->Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
    Icon(Icons.Rounded.CheckCircle,null,tint=MINT,modifier=Modifier.size(56.dp));Text("You're all caught up",fontSize=22.sp,fontWeight=FontWeight.Bold)
    Text("${kept+marked.size} items reviewed",color=MUTED);Button(onClick={review=true}){Text("Review delete candidates")}
    TextButton(onClick={items=load();index=0}){Text("Refresh gallery")}
   }
   else->{val item=items[index]
    Text("${index+1} OF ${items.size}",color=MUTED,fontSize=11.sp)
    Spacer(Modifier.height(8.dp))
    CardMedia(item,Modifier.weight(1f)){keep->if(keep)kept++ else marked=marked+item;last=keep to item;index++}
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
     Action(Icons.Rounded.Close,ROSE,"Mark delete"){marked=marked+item;last=false to item;index++}
     Action(Icons.Rounded.Undo,MUTED,"Undo",last!=null){last?.let{(wasKept,old)->if(wasKept)kept=(kept-1).coerceAtLeast(0) else marked=marked.filterNot{it.id==old.id};index=(index-1).coerceAtLeast(0);last=null}}
     Action(Icons.Rounded.Favorite,MINT,"Keep"){kept++;last=true to item;index++}
    }
    Text("Swipe right to keep • Swipe left to mark for review",color=MUTED,fontSize=11.sp,modifier=Modifier.align(Alignment.CenterHorizontally))
   }
  }
 }
 if(review) ModalBottomSheet(onDismissRequest={review=false},containerColor=PANEL){
  Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).padding(bottom=28.dp)){
   Text("Review before deleting",fontSize=22.sp,fontWeight=FontWeight.Bold)
   Text("${marked.size} items marked. Nothing has been deleted.",color=MUTED,fontSize=13.sp)
   Spacer(Modifier.height(12.dp))
   if(marked.isEmpty())Text("No delete candidates.",color=MUTED)
   marked.forEach{m->Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
    AsyncImage(m.uri,null,Modifier.size(54.dp).clip(RoundedCornerShape(9.dp)),contentScale=ContentScale.Crop)
    Spacer(Modifier.width(10.dp));Text(m.name,Modifier.weight(1f),maxLines=1)
    TextButton(onClick={marked=marked.filterNot{it.id==m.id}}){Text("Keep",color=MINT)}
   }}
   OutlinedButton(onClick={review=false},modifier=Modifier.fillMaxWidth()){Text("Done")}
   Text("Deletion is disabled in this first test build.",color=MUTED,fontSize=11.sp)
  }
 }
}

@Composable private fun Stat(label:String,value:String,modifier:Modifier){
 Column(modifier.clip(RoundedCornerShape(14.dp)).background(PANEL).padding(11.dp)){
  Text(value,fontSize=21.sp,fontWeight=FontWeight.Bold);Text(label,color=MUTED,fontSize=9.sp,letterSpacing=1.sp)
 }
}
@Composable private fun CardMedia(item:Media,modifier:Modifier,onSwipe:(Boolean)->Unit){
 var dx by remember(item.id){mutableFloatStateOf(0f)}
 Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(PANEL).padding(10.dp)){
  Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF252B37)).pointerInput(item.id){
   detectDragGestures(onDragEnd={if(dx>100f)onSwipe(true) else if(dx< -100f)onSwipe(false);dx=0f},onDragCancel={dx=0f},onDrag={change,amount->change.consume();dx+=amount.x})
  }){
   AsyncImage(item.uri,item.name,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
   if(item.video)Icon(Icons.Rounded.PlayCircle,"Video",tint=Color.White,modifier=Modifier.align(Alignment.Center).size(58.dp))
   if(dx>45f)Text("KEEP",Modifier.align(Alignment.TopStart).padding(12.dp).background(MINT.copy(alpha=.2f),RoundedCornerShape(8.dp)).padding(10.dp),color=MINT,fontWeight=FontWeight.Bold)
   if(dx< -45f)Text("DELETE REVIEW",Modifier.align(Alignment.TopEnd).padding(12.dp).background(ROSE.copy(alpha=.2f),RoundedCornerShape(8.dp)).padding(10.dp),color=ROSE,fontWeight=FontWeight.Bold)
  }
  Spacer(Modifier.height(10.dp));Text(item.name,fontWeight=FontWeight.SemiBold,maxLines=1)
  Text(SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(Date(item.date*1000)),color=MUTED,fontSize=12.sp)
 }
}
@Composable private fun Action(icon:androidx.compose.ui.graphics.vector.ImageVector,tint:Color,desc:String,enabled:Boolean=true,onClick:()->Unit){
 FilledTonalIconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(58.dp),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=tint.copy(alpha=.15f),contentColor=tint)){Icon(icon,desc,modifier=Modifier.size(27.dp))}
}