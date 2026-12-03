package com.lockedin
import android.app.*
import android.content.*
import android.os.*
import android.media.*

object Scheduler{
 fun all(c:Context){val pm=Store.p(c).getBoolean("mot",true);for((k,h) in listOf("mot_m" to 8,"mot_a" to 14,"mot_e" to 19))if(pm)at(c,k,h,0) else cancel(c,k)
  Store.tasks(c).forEach{if(it.date==""||(it.date.startsWith("~")&&it.date.substring(1)<=Store.day()))at(c,"pre_"+it.id,it.h,it.m,5) else atDate(c,if(it.date.startsWith("~"))it.copy(date=it.date.substring(1)) else it,true)}
  Store.tasks(c).forEach{val dt=it.date;if(dt==""||(dt.startsWith("~")&&dt.substring(1)<=Store.day()))at(c,it.id,it.h,it.m) else atDate(c,if(dt.startsWith("~"))it.copy(date=dt.substring(1)) else it)};audit(c);evening(c);at(c,"audmorn",9,0);at(c,"audmorn2",11,15);missAll(c)}
 fun missAt(c:Context,t:Task){val cal=java.util.Calendar.getInstance().apply{set(java.util.Calendar.HOUR_OF_DAY,t.h);set(java.util.Calendar.MINUTE,t.m);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0);add(java.util.Calendar.MINUTE,15);if(timeInMillis<=System.currentTimeMillis())add(java.util.Calendar.DAY_OF_YEAR,1)};soft(c,"miss_"+t.id,cal.timeInMillis)}
 fun missAll(c:Context){Store.tasks(c).filter{it.strict&&(it.date==""||it.date.startsWith("~")||it.date==Store.day())}.forEach{missAt(c,it)}}
 fun atDate(c:Context,t:Task,pre:Boolean=false){val p=t.date.split("-");if(p.size<3)return;val cal=java.util.Calendar.getInstance().apply{set(p[0].toInt(),p[1].toInt()-1,p[2].toInt(),t.h,t.m,0);set(java.util.Calendar.MILLISECOND,0)};if(pre)cal.add(java.util.Calendar.MINUTE,-5);if(cal.timeInMillis<=System.currentTimeMillis())return;sched(c,if(pre)"pre_"+t.id else t.id,cal.timeInMillis)}
 fun evening(c:Context)=at(c,"evening",18,0)
 fun audit(c:Context)=at(c,"audit",Store.p(c).getInt("ah",22),Store.p(c).getInt("am",0))
 private fun pi(c:Context,id:String)=PendingIntent.getBroadcast(c,id.hashCode(),Intent(c,AlarmReceiver::class.java).putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun at(c:Context,id:String,h:Int,m:Int,off:Int=0){
  val cal=java.util.Calendar.getInstance().apply{set(java.util.Calendar.HOUR_OF_DAY,h);set(java.util.Calendar.MINUTE,m);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0);add(java.util.Calendar.MINUTE,-off);if(timeInMillis<=System.currentTimeMillis())add(java.util.Calendar.DAY_OF_YEAR,1)}
  sched(c,id,cal.timeInMillis)}
 fun sched(c:Context,id:String,whenMs:Long){
  val am=c.getSystemService(AlarmManager::class.java)
  val show=PendingIntent.getActivity(c,9,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
  try{
   if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setAlarmClock(AlarmManager.AlarmClockInfo(whenMs,show),pi(c,id))
   else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id))
  }catch(e:SecurityException){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id))}}
 fun exact(c:Context,id:String,whenMs:Long){val am=c.getSystemService(AlarmManager::class.java)
  try{if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id)) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id))}catch(e:SecurityException){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id))}}
 fun soft(c:Context,id:String,whenMs:Long){c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenMs,pi(c,id))}
 fun cancel(c:Context,id:String){val am=c.getSystemService(AlarmManager::class.java);am.cancel(pi(c,id));am.cancel(pi(c,"pre_"+id))}
}
object N{
 fun ch(c:Context){val nm=c.getSystemService(NotificationManager::class.java)
  nm.createNotificationChannel(NotificationChannel("nag2","Strict task alerts",NotificationManager.IMPORTANCE_HIGH).apply{setSound(null,null);enableVibration(true)})
  nm.createNotificationChannel(NotificationChannel("guard","App blocker",NotificationManager.IMPORTANCE_LOW))
  nm.createNotificationChannel(NotificationChannel("mini","Mini reminders",NotificationManager.IMPORTANCE_DEFAULT))
  nm.createNotificationChannel(NotificationChannel("zv","ZARVIS",NotificationManager.IMPORTANCE_DEFAULT))}
 private fun open(c:Context,extra:String?=null)=PendingIntent.getActivity(c,7,Intent(c,MainActivity::class.java).apply{flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP;if(extra!=null)putExtra(extra,true)},PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun act(c:Context,id:String,mode:String)=PendingIntent.getBroadcast(c,(id+mode).hashCode(),Intent(c,StartReceiver::class.java).putExtra("id",id).putExtra("mode",mode),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun skipPi(c:Context,id:String)=PendingIntent.getActivity(c,(id+"skipui").hashCode(),Intent(c,MainActivity::class.java).putExtra("skipId",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 fun nag(c:Context,t:Task):Notification{ch(c);val txt=L.line(c,"nag"+L.inten(c))
  return Notification.Builder(c,"nag2").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(t.title+" ("+t.time+")").setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt))
   .setOngoing(true).setCategory(Notification.CATEGORY_ALARM).setFullScreenIntent(open(c),true).setContentIntent(open(c))
   .addAction(0,L.t(c,"start_a"),act(c,t.id,"start")).addAction(0,L.t(c,"skip_a"),skipPi(c,t.id)).build()}
 fun missed(c:Context,t:Task){ch(c);val txt=Zarvis.missTxt(c,t.title)
  val pi=PendingIntent.getActivity(c,("miss"+t.id).hashCode(),Intent(c,MainActivity::class.java).putExtra("zchat",true).putExtra("zq",txt).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  c.getSystemService(NotificationManager::class.java).notify(("miss"+t.id).hashCode(),Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.NAME+" · "+t.title).setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt)).setAutoCancel(true).setContentIntent(pi).build())}
 fun idle(c:Context):Notification{ch(c);return Notification.Builder(c,"mini").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Locked In").build()}
 fun mini(c:Context,t:Task){ch(c);c.getSystemService(NotificationManager::class.java).notify(t.id.hashCode(),Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.NAME+" · "+t.title).setContentText(Zarvis.startTxt(c,t.title)).setAutoCancel(true).setContentIntent(open(c)).build())}
 fun evening(c:Context){ch(c)
  val u=Store.undone(c);val txt=Zarvis.eveTxt(c,u)
  c.getSystemService(NotificationManager::class.java).notify(4,Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.NAME).setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt)).setAutoCancel(true).setContentIntent(open(c)).build())}
 fun motivation(c:Context){if(!Zarvis.casualOk(c))return;Zarvis.casualSent(c);ch(c);val txt=Zarvis.casualTxt(c);c.getSystemService(NotificationManager::class.java).notify(6,Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.casualTitle(c)).setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt)).setAutoCancel(true).setContentIntent(open(c)).build())}
 fun pre(c:Context,t:Task){if(!Zarvis.on(c,"tr",true))return;ch(c);val txt=Zarvis.preTxt(c,t.title);c.getSystemService(NotificationManager::class.java).notify(("pre"+t.id).hashCode(),Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.NAME+" · "+t.title+" ("+t.time+")").setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt)).setAutoCancel(true).setContentIntent(open(c)).build())}
 fun remaining(c:Context,t:Task,left:Int){if(!Zarvis.on(c,"tr",true))return;ch(c)
  val x=if(left>=60)(if(left%60==0)L.f(c,"t_h","h" to (left/60).toString()) else L.f(c,"t_hm","h" to (left/60).toString(),"m" to (left%60).toString())) else L.f(c,"t_m","m" to left.toString())
  val txt=Zarvis.remTxt(c,t.title,x)
  c.getSystemService(NotificationManager::class.java).notify(("rem"+t.id).hashCode(),Notification.Builder(c,"zv").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(Zarvis.NAME+" · "+t.title).setContentText(txt).setStyle(Notification.BigTextStyle().bigText(txt)).setAutoCancel(true).setContentIntent(open(c)).build())}
 fun risk(c:Context){ch(c);val x=Zarvis.riskTxt(c)
  c.getSystemService(NotificationManager::class.java).notify(9,Notification.Builder(c,"nag2").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(Zarvis.NAME+" · "+L.t(c,"risk_t")).setContentText(x).setStyle(Notification.BigTextStyle().bigText(x)).setAutoCancel(true).setContentIntent(open(c,"audit")).build())}
 fun auditNote(c:Context){ch(c);c.getSystemService(NotificationManager::class.java).notify(3,Notification.Builder(c,"nag2").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(Zarvis.NAME+" · "+L.t(c,"audnote")).setContentText(Zarvis.auditTxt(c)).setAutoCancel(true).setContentIntent(open(c,"audit")).setFullScreenIntent(open(c,"audit"),true).build())}
}
class AlarmReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
 val id=i.getStringExtra("id")?:return
 if(id=="dndoff"){Dnd.off(c);return}
 if(id.startsWith("rem1_")||id.startsWith("rem2_")){val tid=id.substring(5);val t=Store.tasks(c).firstOrNull{it.id==tid}?:return;val e=Store.log(c).optJSONObject(tid)
  if(e==null||!e.has("s")||e.has("e")||e.has("x"))return;val left=((e.getLong("s")+t.dur*60000L-System.currentTimeMillis())/60000).toInt();if(left>0)N.remaining(c,t,left);return}
 if(id=="audit"){Scheduler.audit(c);N.auditNote(c);val nw=System.currentTimeMillis();Scheduler.exact(c,"audrem1",nw+45*60000L);Scheduler.exact(c,"audrem2",nw+120*60000L);return}
 if(id=="audrem1"||id=="audrem2"){if(!Store.p(c).getBoolean("aud_"+Store.day(),false)&&Store.todays(c).any{it.strict})N.risk(c);return}
 if(id=="audmorn"||id=="audmorn2"){val hh=if(id=="audmorn")9 else 11;val mm=if(id=="audmorn")0 else 15;Scheduler.at(c,id,hh,mm);if(Store.auditPending(c))N.risk(c);return}
 if(id=="evening"){Scheduler.evening(c);N.evening(c);return}
 if(id.startsWith("mot_")){val hh=when(id){"mot_m"->8;"mot_a"->14;else->19};Scheduler.at(c,id,hh,0);if(Store.p(c).getBoolean("mot",true))N.motivation(c);return}
 if(id.startsWith("miss_")){val tid=id.removePrefix("miss_");val tk=Store.tasks(c).firstOrNull{it.id==tid}?:return
  if(tk.date==""||tk.date.startsWith("~"))Scheduler.missAt(c,tk)
  if(Store.todays(c).none{it.id==tid})return
  val e=Store.log(c).optJSONObject(tid);if(e!=null&&(e.has("s")||e.has("x")||e.has("e")))return
  if(!Zarvis.on(c,"miss",true)||Zarvis.quiet(c))return
  N.missed(c,tk);return}
 if(id.startsWith("pre_")){val tid=id.removePrefix("pre_");val tk=Store.tasks(c).firstOrNull{it.id==tid}?:return
  if(tk.date==""||tk.date.startsWith("~"))Scheduler.at(c,id,tk.h,tk.m,5) else if(tk.date!=Store.day())return
  if(Store.log(c).has(tid))return;N.pre(c,tk);return}
 val t=Store.tasks(c).firstOrNull{it.id==id}?:return
 if(t.date!=""&&!t.date.startsWith("~")&&t.date!=Store.day())return
 if(t.date==""||t.date.startsWith("~"))Scheduler.at(c,t.id,t.h,t.m)
 if(t.strict)c.startForegroundService(Intent(c,NagService::class.java)) else{N.mini(c,t);Store.mark(c,t.id,"fired",true);if(t.date!=""&&!t.date.startsWith("~"))Store.saveTasks(c,Store.tasks(c).filter{it.id!=t.id})}}}
class StartReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
 val id=i.getStringExtra("id")?:return
 if(i.getStringExtra("mode")=="start")Store.start(c,id) else Store.skip(c,id)
 c.stopService(Intent(c,NagService::class.java));c.getSystemService(NotificationManager::class.java).cancel(1)
 if(Store.pending(c)!=null)c.startForegroundService(Intent(c,NagService::class.java))}}
class BootReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){Scheduler.all(c);GuardService.ensure(c);if(Store.pending(c)!=null)c.startForegroundService(Intent(c,NagService::class.java))}}
class NagService:Service(){
 private val h=Handler(Looper.getMainLooper())
 private var mp:MediaPlayer?=null
 private fun ring(){if(mp?.isPlaying==true)return
  try{val u=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?:RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
   val ts=Store.p(this).getString("tone",null)
   fun mk(x:android.net.Uri)=MediaPlayer().apply{setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());setDataSource(this@NagService,x);isLooping=true;prepare();start()}
   mp=try{mk(if(ts!=null)android.net.Uri.parse(ts) else u)}catch(e:Exception){mk(u)}}catch(e:Exception){}}
 private fun hush(){try{mp?.release()}catch(e:Exception){};mp=null}
 private val loop=object:Runnable{override fun run(){
  val t=Store.pending(this@NagService)
  if(t==null){hush();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return}
  @Suppress("DEPRECATION")
  getSystemService(PowerManager::class.java).newWakeLock(PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,"li:nag").acquire(10000)
  ring()
  getSystemService(NotificationManager::class.java).notify(1,N.nag(this@NagService,t))
  if(Store.p(this@NagService).getBoolean("vib",true))getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createWaveform(longArrayOf(0,500,250,500),-1))
  h.postDelayed(this,10000)}}
 override fun onBind(i:Intent?):IBinder?=null
 override fun onStartCommand(i:Intent?,f:Int,s:Int):Int{
  val n=Store.pending(this)?.let{N.nag(this,it)}?:N.idle(this)
  if(Build.VERSION.SDK_INT>=34)startForeground(1,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1,n)
  h.removeCallbacks(loop);h.post(loop);return START_STICKY}
 override fun onDestroy(){h.removeCallbacks(loop);hush()}
}
