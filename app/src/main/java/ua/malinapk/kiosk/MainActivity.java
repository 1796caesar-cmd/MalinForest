package ua.malinapk.kiosk;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Html;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;
import java.net.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaPlayer;
import android.media.AudioManager;
import android.text.InputType;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.provider.Settings;

public class MainActivity extends Activity {
  private static final String RELEASE_API="https://api.github.com/repos/1796caesar-cmd/MalinForest/releases/latest";
  private long updateDownloadId=-1;
  private BroadcastReceiver updateReceiver;
  private AlertDialog updateProgressDialog;
  private ProgressBar updateProgressBar;
  private TextView updateProgressPercent, updateProgressBytes, updateProgressStatus;
  private Uri downloadedUpdateUri;
  private android.app.DownloadManager updateManager;
  private final Runnable updateProgressPoll=new Runnable(){@Override public void run(){refreshUpdateProgress();}};
  private static final String SITE="https://malinapk.net/";
  private static final String WEATHER_URL="https://api.open-meteo.com/v1/forecast?latitude=50.77&longitude=29.24&current=temperature_2m,weather_code&hourly=temperature_2m,weather_code&timezone=Europe%2FKyiv&forecast_days=2";
  private static final String[] NEWS_URLS={"https://www.openforest.org.ua/feed/", "https://www.openforest.org.ua/section/news/feed/"};
  private static final String FOREST_HOME="https://www.openforest.org.ua/";
  private static final String FOREST_NEWS="https://www.openforest.org.ua/section/news/";
  private static final int NEWS_CACHE_VERSION=10;
  private static final String HOLIDAY_URL="https://daytoday.ua/sogodni/";
  private static final int HOLIDAY_CACHE_VERSION=2;
  private static final int PICK_FOLDER=44, PICK_DATA=45, PICK_NEW_YEAR_FOLDER=46;
  private final Handler handler=new Handler(Looper.getMainLooper());
  private final ArrayList<Uri> playlist=new ArrayList<>();
  private final ArrayList<String> holidays=new ArrayList<>();
  private FrameLayout root, content, videoLayer, bottomPanel, tickerViewport, gameOverlay, alertTile;
  private WebView alertWeb;
  private TextView alertCaption;
  private boolean alertEditing=false;
  private TextView alertMoveHandle,alertResizeHandle,alertFinishHandle;
  private static final long ALERT_EDIT_DURATION_MS=60000L;
  private long alertEditDeadline=0;
  private final Runnable alertEditTick=new Runnable(){@Override public void run(){
    if(!alertEditing)return;
    long remaining=alertEditDeadline-SystemClock.elapsedRealtime();
    if(remaining<=0){stopAlertEditing(true);return;}
    if(alertFinishHandle!=null)alertFinishHandle.setText("Готово · "+((remaining+999)/1000)+" с");
    handler.postDelayed(this,Math.min(1000L,remaining));
  }};
  private int alertLoadedSource=-1,alertLoadedZoom=-1;
  private boolean alertNativeMute=false;
  private androidx.webkit.ScriptHandler alertZoomScript;
  private LinearLayout topPanel;
  private TextView gamesButton, gameTimerLabel;
  private int gameMode=-1, gameLives=3, gameIndex=0;
  private static final int DIFFERENCES_MODE=3;
  private static final String[] GAME_NAMES={"Де я росту?","Де я живу?","Їстівний чи неїстівний?","Знайди відмінності"};
  private static final String[] GAME_KEYS={"game_trees_enabled","game_animals_enabled","game_mushrooms_enabled","game_differences_enabled"};
  private ArrayList<DifferenceGameView.Level> differenceLevels;
  private Bitmap gameBackgroundBitmap, newsBackgroundBitmap;
  private long gameLastTouch=0;
  private boolean gameFinished=false, gameBusy=false;
  private final ArrayList<String> gameQueue=new ArrayList<>(), remainingTrees=new ArrayList<>();
  private final Random gameRandom=new Random();
  private final Runnable gameIdle=new Runnable(){@Override public void run(){if(gameOverlay==null)return;long left=gameTimeoutMs()-(System.currentTimeMillis()-gameLastTouch);if(left<=0){closeGames();return;}if(gameTimerLabel!=null)gameTimerLabel.setText("◷ "+String.format(Locale.US,"%02d:%02d",(left+999)/1000/60,(left+999)/1000%60));handler.postDelayed(this,500);}};
  private FitVideoView video;
  private WebView web, youtubeWeb;
  private boolean activityResumed=false, youtubeActive=false;
  private FrameLayout youtubeTile;
  private TextView youtubeHeader, youtubeMoveHandle, youtubeResizeHandle;
  private boolean youtubeEditing=false;
  private TextView prompt, clock, date, newYearCountdown, weather, forecast, empty, tickerText;
  private TextSwitcher holidaySwitcher;
  private int index=0, timeout=120000, lastPosition=0, holidayIndex=0;
  private boolean siteOpen=false;
  private Uri folder, newYearFolder;
  private SeasonOverlayView seasonVideoOverlay;
  private long lastTouch;
  private String cachedNews="";
  private final ArrayList<ScreenNews> tickerNewsSource=new ArrayList<>();
  private boolean tickerNewsLoading=false;
  private String newsFilterDay="";
  private static final int[] NEWS_PERIODS={1,2,3,6,12,0};
  private static final String[] NEWS_PERIOD_LABELS={"Останній місяць","Останні 2 місяці","Останні 3 місяці","Останні пів року","Останній рік","За весь час"};
  private static class ScreenNews {
    String id,title,description,image,source,date;
    ScreenNews(String i,String t,String d,String im,String so,String da){
      id=i;title=t;description=d;image=im;source=so;date=da;
    }
  }
  private final ArrayList<ScreenNews> screenNews=new ArrayList<>();
  private final HashSet<String> displayedNewsIds=new HashSet<>();
  private FrameLayout screenNewsPanel;
  private WebView screenNewsText;
  private String screenNewsTitle="", screenNewsBody="";
  private boolean screenNewsShowing=false;
  private final ArrayList<String> activeNewsPhotos=new ArrayList<>();
  private int activeNewsPhotoIndex=0;
  private ImageView activeNewsPhotoView;
  // Small in-memory image cache. Never stores full articles or images on disk.
  private final android.util.LruCache<String,android.graphics.Bitmap> newsImageMemory =
    new android.util.LruCache<String,android.graphics.Bitmap>(12*1024){
      @Override protected int sizeOf(String key,android.graphics.Bitmap value){
        return Math.max(1,value.getByteCount()/1024);
      }
    };
  private final java.util.Set<String> newsImagesLoading =
    java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
  private final java.util.concurrent.ExecutorService newsImageWorkers =
    java.util.concurrent.Executors.newFixedThreadPool(2);

  private final Runnable nextNewsPhoto=new Runnable(){@Override public void run(){
    if(!screenNewsShowing||activeNewsPhotoView==null||activeNewsPhotos.size()<2)return;
    activeNewsPhotoIndex=(activeNewsPhotoIndex+1)%activeNewsPhotos.size();
    displayNewsPhoto(activeNewsPhotoView,activeNewsPhotos.get(activeNewsPhotoIndex));
    handler.postDelayed(this,newsPhotoDurationMs());
  }};
  private long newsPhotoDurationMs(){
    int v=getPreferences(0).getInt("screen_news_photo_seconds",10);
    return (v==5||v==10||v==20||v==30?v:10)*1000L;
  }
  private int completedVideosSinceNews=0;
  private long newsRefreshAt=0;
  private final Runnable closeScreenNews=()->finishScreenNews();
  private final Runnable newsPoll=new Runnable(){@Override public void run(){
    if(getPreferences(0).getBoolean("screen_news_enabled",false))refreshScreenNews();
    handler.postDelayed(this,5*60*1000L);
  }};

  private String pendingNews=null;
  private String holidayDate="";
  private Uri dataFolder;
  private final LinkedHashMap<String,ArrayList<String>> facts=new LinkedHashMap<>();
  private final HashMap<String,Integer> factPositions=new HashMap<>();
  private final HashMap<String,ArrayList<Integer>> factOrders=new HashMap<>();
  private final Random factRandom=new Random();
  private final ArrayList<Person> people=new ArrayList<>();
  private final ArrayList<String> topItems=new ArrayList<>();
  private TextView newsBadge;
  private TextSwitcher holidayLabel;
  private String currentTopSignature="";
  private int topCursor=0;
  // Manual playback is transient; scheduled playback and settings remain unchanged.
  private static final int MANUAL_NONE=0, MANUAL_BIRTHDAY=1, MANUAL_JUBILEE=2,
    MANUAL_SILENCE=3, MANUAL_NEWS=4;
  private int manualMode=MANUAL_NONE, manualIndex=0;
  private FrameLayout manualBar, manualMessage;
  private AlertDialog manualDialog;
  private final ArrayList<ScreenNews> manualNews=new ArrayList<>();
  private final Runnable manualIdle=()->finishManual(true);
  private final Runnable nextBirthdayCard=()->showNextBirthday();
  private boolean inManual(){return manualMode!=MANUAL_NONE;}
  private boolean restoreAfterScheduledSilence=false;
  private FrameLayout birthdayOverlay;
  private boolean birthdayShowing=false;
  private MediaPlayer birthdayMusic, gameSound, currentVideoPlayer, silenceSound;
  private FrameLayout silenceOverlay;
  private boolean silenceActive=false, silencePausedBirthday=false;
  private String lastSilenceDay="";
  private final ArrayList<Boolean> birthdayDeferred=new ArrayList<>();
  private boolean currentBirthdayDeferred=false;
  private String lastBirthdaySlot="";
  private final ArrayList<Person> birthdayQueue=new ArrayList<>();
  private int birthdayQueueIndex=0, categoryIndex=0;
  private long categoryStarted=0;
  private String currentCategory="";
  private final ArrayList<String> activeCategories=new ArrayList<>();
  private boolean tickerRunning=false;
  private static class Person {String name,surname,position,department;int day,month,year;Person(String n,String sn,String pos,String dep,int d,int m,int y){name=n;surname=sn;position=pos;department=dep;day=d;month=m;year=y;}}
  private boolean isManagement(Person p){return p.department!=null&&p.department.trim().replaceAll("\\s+"," ").equalsIgnoreCase("Апарату управління");}
  private String birthdayDetail(Person p){String pos=p.position==null?"":p.position.trim(),dep=p.department==null?"":p.department.trim();return pos.isEmpty()?dep:(dep.isEmpty()?pos:pos+" • "+dep);}
  private String birthdayEntry(Person p,boolean monthly){String first=(monthly?String.format(new Locale("uk","UA"),"%02d.%02d ● ",p.day,p.month):"")+p.name;String detail=birthdayDetail(p);return detail.isEmpty()?first:first+"\n"+detail;}
  private boolean enabled(String key){return getPreferences(0).getBoolean(key,!"birthday_photos".equals(key));}
  private boolean gameEnabled(int mode){return mode>=0&&mode<GAME_KEYS.length&&enabled(GAME_KEYS[mode]);}
  private int enabledGameCount(){int count=0;for(int i=0;i<GAME_KEYS.length;i++)if(gameEnabled(i))count++;return count;}
  private boolean gamesAvailable(){return enabled("games")&&enabledGameCount()>0;}
  private boolean anyTicker(){return (!youtubeReplacesBackground()&&enabled("news")&&!cachedNews.isEmpty())||enabled("facts");}

  private final Runnable idle=()->{if(siteOpen&&System.currentTimeMillis()-lastTouch>=timeout)showVideo();};
  private final Runnable tick=new Runnable(){@Override public void run(){updateClock();checkSilence();refreshYoutubeMode(false);checkNewsFilterDay();handler.postDelayed(this,1000);}};
  private final Runnable refresh=new Runnable(){@Override public void run(){
    if(folder!=null)loadFolder(folder,false);
    loadWeather();loadNews();loadHolidays();if(dataFolder!=null)loadData();
    handler.postDelayed(this,15*60*1000);
  }};
  private final Runnable rotateHoliday=new Runnable(){@Override public void run(){
    updateTopRotation();
    handler.postDelayed(this,topIntervalSeconds()*1000L);
  }};
  private int topIntervalSeconds(){int n=getPreferences(0).getInt("top_interval_seconds",10);return n>=5&&n<=30&&n%5==0?n:10;}
  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
  private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
  private TextView label(String s,int sp,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(sp);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
  // Settings presentation only. The activity theme, saved preferences and playback remain intact.
  private static final int GLASS_TEXT=0xFFF4F5F7, GLASS_MUTED=0xFFD1D4D9, GLASS_ACCENT=0xFF86BAF4;
  private Context glassContext(){return new ContextThemeWrapper(this,android.R.style.Theme_Material_Dialog_Alert);}
  private android.content.res.ColorStateList glassStateTint(int checked,int normal){
    return new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{checked,normal});
  }
  private GradientDrawable glassShape(int color,int radius,int stroke){
    GradientDrawable shape=bg(color,radius);shape.setStroke(dp(1),stroke);return shape;
  }
  private Drawable glassTile(){
    return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),
      glassShape(0x19FFFFFF,14,0x42FFFFFF),bg(Color.WHITE,14));
  }
  private void styleGlassSwitch(Switch toggle){
    toggle.setThumbTintList(glassStateTint(Color.WHITE,0xFFD4D7DC));
    toggle.setTrackTintList(glassStateTint(0xFF679CD9,0xFF70757C));
  }
  private void styleGlassControls(View view){
    if(view instanceof TextView){
      TextView t=(TextView)view;
      if(t.getCurrentTextColor()!=GLASS_MUTED&&t.getCurrentTextColor()!=GLASS_ACCENT)t.setTextColor(GLASS_TEXT);
      if(t instanceof EditText)((EditText)t).setHintTextColor(GLASS_MUTED);
      if(t instanceof CheckedTextView)((CheckedTextView)t).setCheckMarkTintList(glassStateTint(GLASS_ACCENT,GLASS_MUTED));
      if(t instanceof Switch)styleGlassSwitch((Switch)t);
      else if(t instanceof CompoundButton)((CompoundButton)t).setButtonTintList(glassStateTint(GLASS_ACCENT,GLASS_MUTED));
      else if(t instanceof Button){t.setAllCaps(false);t.setTextColor(GLASS_ACCENT);}
    }
    if(view instanceof SeekBar){
      SeekBar seek=(SeekBar)view;
      seek.setThumbTintList(android.content.res.ColorStateList.valueOf(GLASS_ACCENT));
      seek.setProgressTintList(android.content.res.ColorStateList.valueOf(GLASS_ACCENT));
      seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF777C84));
    }
    if(view instanceof NumberPicker&&Build.VERSION.SDK_INT>=29)((NumberPicker)view).setTextColor(GLASS_TEXT);
    if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;
      for(int i=0;i<group.getChildCount();i++)styleGlassControls(group.getChildAt(i));
    }
  }
  private void styleGlassWindow(Dialog dialog,boolean wide){
    Window w=dialog.getWindow();if(w==null)return;
    boolean blur=false;
    if(Build.VERSION.SDK_INT>=31){
      try{WindowManager wm=(WindowManager)getSystemService(Context.WINDOW_SERVICE);blur=wm!=null&&wm.isCrossWindowBlurEnabled();
        if(blur){w.setBackgroundBlurRadius(dp(22));w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
          WindowManager.LayoutParams params=w.getAttributes();params.setBlurBehindRadius(dp(10));w.setAttributes(params);}
      }catch(Exception ignored){blur=false;}
    }
    // On devices without system window blur, retain a darker translucent surface for legibility.
    w.setBackgroundDrawable(glassShape(blur?0xB83B3D42:0xD93B3D42,24,0x68FFFFFF));
    w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0.32f);
    w.setWindowAnimations(android.R.style.Animation_Dialog);
    int width=Math.min(dp(wide?940:680),Math.max(dp(200),getResources().getDisplayMetrics().widthPixels-dp(36)));
    w.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
  }
  private <T extends Dialog> T showGlass(T dialog,boolean wide){
    dialog.show();styleGlassWindow(dialog,wide);
    if(dialog instanceof AlertDialog){
      AlertDialog alert=(AlertDialog)dialog;
      ListView list=alert.getListView();
      if(list!=null){list.setDivider(null);list.setPadding(dp(14),dp(4),dp(14),dp(8));list.setClipToPadding(false);}
      // Custom forms were originally created using the light activity context.
      // Recolor their existing controls instead of replacing their listeners or state.
      styleGlassControls(alert.getWindow().getDecorView());
      for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
        Button button=alert.getButton(which);if(button!=null){button.setAllCaps(false);button.setTextColor(GLASS_ACCENT);button.setMinHeight(dp(48));}
      }
    }
    return dialog;
  }
  private void showGlassPicker(Dialog picker){picker.show();styleGlassWindow(picker,false);}
  // The same native AlertDialog callbacks are retained for every settings submenu.
  private final class GlassBuilder extends AlertDialog.Builder{
    GlassBuilder(){super(MainActivity.this.glassContext());}
    @Override public AlertDialog.Builder setItems(CharSequence[] items,DialogInterface.OnClickListener listener){
      return super.setAdapter(new GlassRows(items),listener);
    }
    @Override public AlertDialog show(){return showGlass(create(),false);}
  }
  private final class GlassRows extends BaseAdapter{
    private final CharSequence[] items;
    GlassRows(CharSequence[] items){this.items=items;}
    @Override public int getCount(){return items.length;}
    @Override public Object getItem(int position){return items[position];}
    @Override public long getItemId(int position){return position;}
    @Override public View getView(int position,View convertView,ViewGroup parent){
      String text=String.valueOf(items[position]);
      boolean checked=text.startsWith("☑"),toggle=checked||text.startsWith("☐");
      boolean sub=text.trim().endsWith("›");
      if(toggle)text=text.substring(1).trim();
      if(sub)text=text.substring(0,text.lastIndexOf('›')).trim();
      LinearLayout outer=new LinearLayout(glassContext());outer.setOrientation(LinearLayout.VERTICAL);outer.setPadding(0,dp(3),0,dp(3));
      outer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
      LinearLayout row=new LinearLayout(glassContext());row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(56));
      row.setPadding(dp(16),dp(10),dp(14),dp(10));row.setBackground(glassTile());
      outer.addView(row,new LinearLayout.LayoutParams(-1,-2));
      TextView title=label(text,16,false);title.setTextColor(GLASS_TEXT);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
      if(toggle){Switch mark=new Switch(glassContext());mark.setChecked(checked);styleGlassSwitch(mark);
        mark.setClickable(false);mark.setFocusable(false);mark.setLongClickable(false);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark,new LinearLayout.LayoutParams(-2,-2));}
      if(sub||!toggle){TextView arrow=label("›",25,false);arrow.setTextColor(GLASS_MUTED);arrow.setGravity(Gravity.CENTER);
        row.addView(arrow,new LinearLayout.LayoutParams(dp(28),-2));}
      outer.setContentDescription(text+(toggle?(checked?", увімкнено":", вимкнено"):""));
      return outer;
    }
  }
  private interface GlassSelection{void accept(int index);}
  private View glassGrid(String[] names,String[] details,int[] icons,boolean manual,GlassSelection selected){
    ScrollView scroll=new ScrollView(glassContext());scroll.setFillViewport(false);
    LinearLayout column=new LinearLayout(glassContext());column.setOrientation(LinearLayout.VERTICAL);column.setPadding(dp(12),dp(6),dp(12),dp(12));
    scroll.addView(column,new ScrollView.LayoutParams(-1,-2));
    int widthDp=getResources().getConfiguration().screenWidthDp;
    int columns=manual?(widthDp>=480?2:1):(widthDp>=740?3:widthDp>=480?2:1);
    for(int offset=0;offset<names.length;offset+=columns){
      LinearLayout row=new LinearLayout(glassContext());row.setOrientation(LinearLayout.HORIZONTAL);
      column.addView(row,new LinearLayout.LayoutParams(-1,-2));
      for(int col=0;col<columns;col++){
        int i=offset+col;LinearLayout.LayoutParams tileParams=new LinearLayout.LayoutParams(0,-1,1);tileParams.setMargins(dp(5),dp(5),dp(5),dp(5));
        if(i>=names.length){row.addView(new View(this),tileParams);continue;}
        LinearLayout tile=new LinearLayout(glassContext());tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(manual?Gravity.CENTER:Gravity.START);
        tile.setPadding(dp(14),dp(14),dp(14),dp(14));tile.setBackground(glassTile());tile.setElevation(dp(2));tile.setMinimumHeight(dp(manual?136:130));
        SettingsIcon icon=new SettingsIcon(icons[i]);tile.addView(icon,new LinearLayout.LayoutParams(dp(37),dp(37)));
        TextView name=label(names[i],18,true);name.setGravity(manual?Gravity.CENTER:Gravity.START);name.setPadding(0,dp(9),0,dp(5));tile.addView(name,new LinearLayout.LayoutParams(-1,-2));
        TextView detail=label(details[i],13,false);detail.setTextColor(GLASS_MUTED);detail.setGravity(manual?Gravity.CENTER:Gravity.START);tile.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        tile.setFocusable(true);tile.setOnClickListener(v->selected.accept(i));row.addView(tile,tileParams);
      }
    }
    TextView footer=label(manual?"Автоматичне завершення після 1 хв бездіяльності":"ДП «Малинський лісгосп АПК»  •  MalinForest",13,false);
    footer.setTextColor(GLASS_MUTED);footer.setGravity(Gravity.CENTER);footer.setPadding(dp(4),dp(12),dp(4),dp(2));column.addView(footer,new LinearLayout.LayoutParams(-1,-2));
    return scroll;
  }
  private final class SettingsIcon extends View{
    private final int type;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    SettingsIcon(int type){super(MainActivity.this);this.type=type;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private void lines(Canvas c,float... points){Path p=new Path();p.moveTo(points[0],points[1]);for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);c.drawPath(p,paint);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/32f,getHeight()/32f);
      paint.setColor(GLASS_TEXT);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
      switch(type){
        case 0: lines(c,3,24,3,7,13,7,16,10,28,10,28,13);lines(c,3,24,8,14,30,14,26,26,3,26,3,24);break;
        case 1: c.drawRoundRect(3,5,29,23,2,2,paint);lines(c,16,23,16,28);lines(c,10,28,22,28);break;
        case 2: c.drawRoundRect(4,6,28,28,3,3,paint);lines(c,4,12,28,12);lines(c,10,3,10,9);lines(c,22,3,22,9);lines(c,16,16,16,21,20,23);break;
        case 3: lines(c,12,24,12,7,26,4,26,21);lines(c,12,12,26,9);c.drawOval(4,20,12,27,paint);c.drawOval(18,17,26,24,paint);break;
        case 4: c.drawCircle(16,16,13,paint);lines(c,13,10,23,16,13,22,13,10);break;
        case 5: lines(c,16,3,16,21);lines(c,9,14,16,21,23,14);lines(c,4,22,4,28,28,28,28,22);break;
        case 6: c.drawRoundRect(4,15,28,28,2,2,paint);lines(c,4,20,10,23,16,20,22,23,28,20);for(int x:new int[]{9,16,23}){lines(c,x,15,x,9);lines(c,x,6,x+1,4);}break;
        case 7: c.drawRect(5,14,27,28,paint);c.drawRect(3,9,29,14,paint);lines(c,16,9,16,28);c.drawOval(7,3,16,9,paint);c.drawOval(16,3,25,9,paint);break;
        case 8: c.drawRoundRect(12,15,20,28,1,1,paint);Path flame=new Path();flame.moveTo(16,14);flame.cubicTo(9,10,17,7,17,3);flame.cubicTo(24,10,20,14,16,14);c.drawPath(flame,paint);lines(c,8,29,24,29);break;
        case 10: c.drawRoundRect(6,14,26,29,3,3,paint);c.drawArc(10,3,22,23,180,180,false,paint);lines(c,10,13,10,14);lines(c,22,13,22,14);c.drawCircle(16,20,1.5f,paint);lines(c,16,22,16,25);break;
        default:c.drawRoundRect(4,4,28,28,2,2,paint);c.drawRect(8,8,14,15,paint);lines(c,18,8,24,8);lines(c,18,12,24,12);lines(c,8,19,24,19);lines(c,8,23,24,23);break;
      }c.restore();
    }
  }
  private void setTouchPromptVisible(boolean visible){
    if(prompt==null)return;
    if(!visible||inManual()){
      prompt.clearAnimation();prompt.setVisibility(View.GONE);return;
    }
    prompt.setVisibility(View.VISIBLE);
    if(prompt.getAnimation()==null){
      TranslateAnimation bounce=new TranslateAnimation(0,0,0,-dp(7));
      bounce.setDuration(650);bounce.setRepeatCount(Animation.INFINITE);
      bounce.setRepeatMode(Animation.REVERSE);bounce.setInterpolator(new AccelerateDecelerateInterpolator());
      prompt.startAnimation(bounce);
    }
  }
  private String todayKey(){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}

  @Override public void onCreate(Bundle state){
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    immersive();
    timeout=getPreferences(0).getInt("timeout",30000);
    root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
    content=new FrameLayout(this);root.addView(content,new FrameLayout.LayoutParams(-1,-1));

    web=new WebView(this);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setMediaPlaybackRequiresUserGesture(false);
    web.getSettings().setAllowFileAccess(false);
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView view, String url){
        return blockSocial(url);
      }
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request){
        return blockSocial(request.getUrl().toString());
      }
    });
    web.setWebChromeClient(new WebChromeClient());
    web.setVisibility(View.GONE);
    FrameLayout.LayoutParams webParams=new FrameLayout.LayoutParams(-1,-1);
    webParams.topMargin=dp(86);
    content.addView(web,webParams);

    videoLayer=new FrameLayout(this);videoLayer.setBackgroundColor(0xFF101A14);
    content.addView(videoLayer,new FrameLayout.LayoutParams(-1,-1));
    videoLayer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
      if(r-l!=or-ol||b-t!=ob-ot)layoutYoutube();
    });
    video=new FitVideoView(this);
    video.setStretchMode(getPreferences(0).getBoolean("stretch_video",true));
    videoLayer.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
    empty=label("",19,false);empty.setGravity(Gravity.CENTER);
    empty.setPadding(dp(20),dp(20),dp(20),dp(20));
    videoLayer.addView(empty,new FrameLayout.LayoutParams(-1,-1));
    setupScreenNewsPanel();
    seasonVideoOverlay=new SeasonOverlayView(this);
    videoLayer.addView(seasonVideoOverlay,new FrameLayout.LayoutParams(-1,-1));

    // Підказка стоїть НАД нижньою панеллю і не перекриває новини.
    prompt=label("☝  ТОРКНІТЬСЯ ЕКРАНА, ЩОБ ВІДВІДАТИ НАШ САЙТ",19,true);
    prompt.setGravity(Gravity.CENTER);prompt.setPadding(dp(20),dp(13),dp(20),dp(13));
    prompt.setBackground(bg(0xCC0A2017,14));
    FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
    pp.setMargins(dp(15),0,dp(15),dp(68));videoLayer.addView(prompt,pp);
    setTouchPromptVisible(true);

    // Нижня панель поверх повноекранного відео.
    bottomPanel=new FrameLayout(this);bottomPanel.setBackgroundColor(0x99142A20);
    bottomPanel.setPadding(dp(14),0,dp(14),0);
    FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM);
    root.addView(bottomPanel,bp);
    LinearLayout newsRow=new LinearLayout(this);newsRow.setGravity(Gravity.CENTER_VERTICAL);
    bottomPanel.addView(newsRow,new FrameLayout.LayoutParams(-1,-1));
    newsBadge=label("ЛІСОВІ НОВИНИ",13,true);
    newsBadge.setSingleLine(true);newsBadge.setPadding(dp(10),dp(7),dp(10),dp(7));
    newsBadge.setBackground(bg(0xAA37684B,7));
    newsRow.addView(newsBadge,new LinearLayout.LayoutParams(-2,-2));
    tickerViewport=new FrameLayout(this);tickerViewport.setClipChildren(true);
    LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,dp(48),1);
    tp.leftMargin=dp(12);newsRow.addView(tickerViewport,tp);
    tickerText=label("Завантажуємо лісові новини…",17,false);
    tickerText.setSingleLine(true);tickerText.setGravity(Gravity.CENTER_VERTICAL);
    tickerViewport.addView(tickerText,new FrameLayout.LayoutParams(-2,-1));
    restoreDatedTickerNews();
    cachedNews=filteredTickerNews();
    if(!cachedNews.isEmpty())tickerText.setText(cachedNews);
    tickerViewport.post(this::startTicker);

    // Верхня панель: час / свята / погода.
    LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
    top.setPadding(dp(20),dp(8),dp(20),dp(8));top.setBackgroundColor(0x99142A20);
    LinearLayout timeBox=new LinearLayout(this);timeBox.setOrientation(LinearLayout.VERTICAL);
    top.addView(timeBox,new LinearLayout.LayoutParams(0,-2,2));
    clock=label("--:--",28,true);timeBox.addView(clock);
    date=label("",12,false);date.setTextColor(0xFFB8D2C1);timeBox.addView(date);
    newYearCountdown=label("",12,true);newYearCountdown.setTextColor(0xFFFFE2A2);
    newYearCountdown.setMaxLines(2);timeBox.addView(newYearCountdown);

    LinearLayout holidayBox=new LinearLayout(this);holidayBox.setGravity(Gravity.CENTER);
    holidayBox.setOrientation(LinearLayout.VERTICAL);
    top.addView(holidayBox,new LinearLayout.LayoutParams(0,-1,4));
    holidayLabel=new TextSwitcher(this);
    holidayLabel.setFactory(()->{TextView t=label("",11,false);t.setTextColor(0xFFBED7C7);t.setGravity(Gravity.CENTER);t.setSingleLine(true);return t;});
    holidayBox.addView(holidayLabel);
    holidayLabel.setCurrentText("СЬОГОДНІ ВІДЗНАЧАЮТЬ");
    holidaySwitcher=new TextSwitcher(this);
    holidaySwitcher.setFactory(()->{
      TextView t=label("",15,true);t.setGravity(Gravity.CENTER);t.setMaxLines(2);
      t.setEllipsize(TextUtils.TruncateAt.END);return t;
    });
    TranslateAnimation out=new TranslateAnimation(0,0,0,-dp(55));
    out.setDuration(800);out.setInterpolator(new AccelerateDecelerateInterpolator());
    TranslateAnimation in=new TranslateAnimation(0,0,dp(55),0);
    in.setDuration(800);in.setInterpolator(new AccelerateDecelerateInterpolator());
    holidaySwitcher.setOutAnimation(out);holidaySwitcher.setInAnimation(in);
    TranslateAnimation titleOut=new TranslateAnimation(0,0,0,-dp(20));titleOut.setDuration(800);titleOut.setInterpolator(new AccelerateDecelerateInterpolator());
    TranslateAnimation titleIn=new TranslateAnimation(0,0,dp(20),0);titleIn.setDuration(800);titleIn.setInterpolator(new AccelerateDecelerateInterpolator());
    holidayLabel.setOutAnimation(titleOut);holidayLabel.setInAnimation(titleIn);
    holidayBox.addView(holidaySwitcher,new LinearLayout.LayoutParams(-1,dp(44)));
    holidaySwitcher.setCurrentText("Завантажуємо свята…");
    holidayDate=getPreferences(0).getString("holiday_date","");
    if(todayKey().equals(holidayDate) && getPreferences(0).getInt("holiday_cache_version",0)==HOLIDAY_CACHE_VERSION){
      try{
        JSONArray saved=new JSONArray(getPreferences(0).getString("holiday_cache","[]"));
        for(int i=0;i<saved.length();i++)holidays.add(saved.getString(i));
        holidays.removeIf(this::excludeHoliday);
        if(!holidays.isEmpty())updateTopRotation();
      }catch(Exception ignored){}
    }

    LinearLayout weatherBox=new LinearLayout(this);weatherBox.setGravity(Gravity.RIGHT);
    weatherBox.setOrientation(LinearLayout.VERTICAL);
    top.addView(weatherBox,new LinearLayout.LayoutParams(0,-2,3));
    weather=label("Малин · погода…",17,true);weather.setGravity(Gravity.RIGHT);
    weather.setMaxLines(1);weatherBox.addView(weather);
    forecast=label("",13,false);forecast.setTextColor(0xFFBED7C7);
    forecast.setGravity(Gravity.RIGHT);forecast.setMaxLines(2);weatherBox.addView(forecast);
    top.setOnLongClickListener(v->{requestSettings();return true;});
    topPanel=top;root.addView(top,new FrameLayout.LayoutParams(-1,dp(86),Gravity.TOP));

    video.setOnCompletionListener(mp->playNext());
    video.setOnErrorListener((mp,what,extra)->{handler.postDelayed(this::playNext,500);return true;});
    videoLayer.setOnClickListener(v->showSite());video.setOnClickListener(v->showSite());
    prompt.setOnClickListener(v->{if(screenNewsShowing)openDisplayedNews();else showSite();});empty.setOnClickListener(v->showSite());
    prompt.setOnLongClickListener(v->{requestSettings();return true;});
    gamesButton=label("🎮 ІНТЕРАКТИВНІ ІГРИ",17,true);gamesButton.setGravity(Gravity.CENTER);
    gamesButton.setPadding(dp(16),dp(12),dp(16),dp(12));gamesButton.setBackground(bg(0xEE226A3B,14));
    FrameLayout.LayoutParams gb=new FrameLayout.LayoutParams(-2,-2,Gravity.RIGHT|Gravity.BOTTOM);gb.setMargins(0,0,dp(16),dp(65));
    content.addView(gamesButton,gb);gamesButton.setOnClickListener(v->openGameMenu());
    String saved=getPreferences(0).getString("folder",null);
    if(saved!=null)folder=Uri.parse(saved);
    String holidaySaved=getPreferences(0).getString("new_year_folder",null);
    if(holidaySaved!=null)newYearFolder=Uri.parse(holidaySaved);
    loadFolder(folder,true);
    youtubeActive=desiredYoutubeMode();
    playCurrent();
    String dataSaved=getPreferences(0).getString("data_folder",null);
    if(dataSaved!=null){dataFolder=Uri.parse(dataSaved);loadData();}
    reloadYoutubeExcel(false);
    updateVisibility();
    setupAlertTile();
    updateSeasonVisibility();
    handler.post(tick);handler.post(refresh);handler.post(newsPoll);handler.postDelayed(rotateHoliday,topIntervalSeconds()*1000L);
  }

  // Забороняємо відкривати соцмережі, включно з їхніми deep-link адресами.
  private boolean blockSocial(String address){
    if(address==null)return false;
    String lower=address.toLowerCase(Locale.ROOT);
    try{
      Uri uri=Uri.parse(address);
      String host=uri.getHost();
      if(host!=null){
        host=host.toLowerCase(Locale.ROOT);
        String[] domains={"instagram.com","facebook.com","fb.com","fb.watch",
          "youtube.com","youtu.be","m.youtube.com","youtube-nocookie.com",
          "threads.net","messenger.com"};
        for(String domain:domains)
          if(host.equals(domain)||host.endsWith("."+domain))return true;
      }
    }catch(Exception ignored){}
    return lower.startsWith("instagram:")||lower.startsWith("fb:")||
      lower.startsWith("fb-messenger:")||lower.startsWith("youtube:")||
      lower.startsWith("intent://instagram")||lower.startsWith("intent://youtube")||
      lower.contains("package=com.instagram.android")||
      lower.contains("package=com.facebook.katana")||
      lower.contains("package=com.google.android.youtube");
  }

  // Безперервна стрічка: наступний запис іде відразу після попереднього через ●.
  // Прогрес фіксуємо лише після того, як повідомлення повністю залишило екран.
  private final ArrayList<String> tickerParts=new ArrayList<>();
  private ArrayList<String> tickerItems=new ArrayList<>();
  private String tickerCategory="";
  private boolean tickerIsFact=false;
  private int tickerNextPosition=0;
  private float tickerX=0f;
  private long tickerLastFrame=0L;
  private int tickerSpeedDp(){return new int[]{40,60,85,115,150}[Math.max(0,Math.min(4,getPreferences(0).getInt("ticker_speed",2)))];}
  private void tickerSpeedSettings(){
    android.content.SharedPreferences prefs=getPreferences(0);
    String[] names={"Дуже повільно","Повільно","Середня","Швидко","Дуже швидко"};
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(22),dp(14),dp(22),dp(8));
    TextView value=new TextView(this);value.setTextSize(18);value.setGravity(Gravity.CENTER);box.addView(value);
    SeekBar slider=new SeekBar(glassContext());slider.setMax(4);slider.setProgress(Math.max(0,Math.min(4,prefs.getInt("ticker_speed",2))));box.addView(slider);
    value.setText(names[slider.getProgress()]);
    slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar b,int v,boolean user){value.setText(names[v]);if(user)prefs.edit().putInt("ticker_speed",v).apply();}
      public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
    });
    new GlassBuilder().setTitle("Швидкість стрічки").setView(box)
      .setPositiveButton("Зберегти",(d,w)->prefs.edit().putInt("ticker_speed",slider.getProgress()).apply())
      .setNegativeButton("Назад",(d,w)->elementsSettings()).show();
  }
  private static final String TICKER_SEPARATOR="     ●     ";
  private final Runnable tickerFrame=new Runnable(){@Override public void run(){
    if(!tickerRunning||tickerText==null||tickerViewport==null)return;
    long now=android.os.SystemClock.uptimeMillis();
    float elapsed=Math.min(0.05f,Math.max(0f,(now-tickerLastFrame)/1000f));tickerLastFrame=now;
    tickerX-=dp(tickerSpeedDp())*elapsed;
    if(!tickerParts.isEmpty()){
      String first=tickerParts.get(0)+TICKER_SEPARATOR;
      float firstWidth=tickerText.getPaint().measureText(first);
      if(tickerX+firstWidth<=0){
        tickerX+=firstWidth;
        tickerParts.remove(0);
        int completed=tickerNextPosition-tickerParts.size();
        int next=((completed%tickerItems.size())+tickerItems.size())%tickerItems.size();
        factPositions.put(tickerCategory,next);
        getPreferences(0).edit().putInt("ticker_pos_"+tickerCategory,next).apply();
        if(tickerIsFact&&next==0)shuffleFactOrder(tickerCategory,tickerItems);
        if(now-categoryStarted>=300000||next==0){
          tickerRunning=false;nextCategory();return;
        }
        addTickerPart();
        updateTickerStrip();
      }
    }
    tickerText.setTranslationX(tickerX);
    tickerViewport.postOnAnimation(this);
  }};
  private void addTickerPart(){
    if(tickerItems.isEmpty())return;
    int pos=tickerNextPosition%tickerItems.size();
    int idx=tickerIsFact?factOrder(tickerCategory,tickerItems).get(pos):pos;
    tickerParts.add(tickerItems.get(idx));tickerNextPosition++;
  }
  private void updateTickerStrip(){
    StringBuilder b=new StringBuilder();
    for(String part:tickerParts)b.append(part).append(TICKER_SEPARATOR);
    String message=b.toString();tickerText.setText(message);
    int width=(int)Math.ceil(tickerText.getPaint().measureText(message))+dp(16);
    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)tickerText.getLayoutParams();
    lp.width=Math.max(1,width);tickerText.setLayoutParams(lp);
  }
  private void startTicker(){
    if(tickerViewport==null||tickerText==null)return;
    handler.removeCallbacks(tickerFrame);tickerText.clearAnimation();tickerRunning=false;
    tickerText.setTranslationX(0);
    if(!anyTicker())return;
    if(tickerViewport.getWidth()<=0){tickerViewport.postDelayed(this::startTicker,250);return;}
    rebuildCategories();
    if(activeCategories.isEmpty()){tickerText.setText("Немає повідомлень");return;}
    if(categoryIndex>=activeCategories.size())categoryIndex=0;
    String category=activeCategories.get(categoryIndex);
    if(!category.equals(currentCategory)){currentCategory=category;categoryStarted=android.os.SystemClock.uptimeMillis();}
    ArrayList<String> items=category.equals("Лісові новини")?newsItems():facts.get(category);
    if(items==null||items.isEmpty()){nextCategory();return;}
    tickerCategory=category;tickerItems=new ArrayList<>(items);
    tickerIsFact=!category.equals("Лісові новини");
    tickerNextPosition=((factPositions.containsKey(category)?factPositions.get(category):0)%items.size()+items.size())%items.size();
    tickerParts.clear();
    if(tickerIsFact)factOrder(category,tickerItems);
    for(int i=0;i<Math.min(4,items.size());i++)addTickerPart();
    newsBadge.setText(category.toUpperCase(new Locale("uk","UA")));
    updateTickerStrip();tickerX=tickerViewport.getWidth();tickerText.setTranslationX(tickerX);
    tickerLastFrame=android.os.SystemClock.uptimeMillis();tickerRunning=true;
    tickerViewport.postOnAnimation(tickerFrame);
  }
  // Для кожної категорії окрема випадкова перестановка без повторень.
  // Порядок та позиція зберігаються після закриття додатка.
  private ArrayList<Integer> factOrder(String category,ArrayList<String> items){
    ArrayList<Integer> existing=factOrders.get(category);
    if(existing!=null&&existing.size()==items.size())return existing;
    String key="fact_shuffle_"+category;
    String saved=getPreferences(0).getString(key,"");
    String fingerprint=Integer.toString(items.toString().hashCode());
    ArrayList<Integer> order=new ArrayList<>();
    try{
      String[] parts=saved.split("\\|");
      if(parts.length==2&&fingerprint.equals(parts[0])){
        boolean[] used=new boolean[items.size()];
        for(String n:parts[1].split(",")){
          int i=Integer.parseInt(n);
          if(i<0||i>=items.size()||used[i])throw new IllegalArgumentException();
          used[i]=true;order.add(i);
        }
        if(order.size()!=items.size())order.clear();
      }
    }catch(Exception ignored){order.clear();}
    if(order.size()!=items.size()){
      order.clear();for(int i=0;i<items.size();i++)order.add(i);
      Collections.shuffle(order,factRandom);
      factPositions.put(category,0);
      getPreferences(0).edit().putInt("ticker_pos_"+category,0).apply();
      persistFactOrder(category,items,order);
    }
    factOrders.put(category,order);return order;
  }
  private void shuffleFactOrder(String category,ArrayList<String> items){
    ArrayList<Integer> order=new ArrayList<>(factOrder(category,items));
    Collections.shuffle(order,factRandom);
    // Не повторювати останній факт попереднього кола одразу на старті нового.
    if(order.size()>1){
      ArrayList<Integer> old=factOrders.get(category);
      int previousLast=old.get(old.size()-1);
      if(order.get(0)==previousLast)Collections.swap(order,0,1);
    }
    factOrders.put(category,order);persistFactOrder(category,items,order);
  }
  private void persistFactOrder(String category,ArrayList<String> items,ArrayList<Integer> order){
    StringBuilder b=new StringBuilder(Integer.toString(items.toString().hashCode())).append('|');
    for(int i=0;i<order.size();i++){if(i>0)b.append(',');b.append(order.get(i));}
    getPreferences(0).edit().putString("fact_shuffle_"+category,b.toString()).apply();
  }
  private ArrayList<String> newsItems(){
    ArrayList<String> result=new ArrayList<>();
    for(String part:cachedNews.split("\\s*[●•]\\s*")){String t=part.trim();if(!t.isEmpty())result.add(t);}
    return result;
  }
  private void nextCategory(){categoryIndex=(categoryIndex+1)%Math.max(1,activeCategories.size());currentCategory="";tickerViewport.post(this::startTicker);}
  private void rebuildCategories(){
    activeCategories.clear();if(!youtubeReplacesBackground()&&enabled("news")&&!cachedNews.trim().isEmpty())activeCategories.add("Лісові новини");
    if(enabled("facts"))for(Map.Entry<String,ArrayList<String>> e:facts.entrySet())if(!e.getValue().isEmpty())activeCategories.add(e.getKey());
  }
  // One entry per tick, grouped in the required order. Today's birthdays are excluded from the monthly group.
  private void updateTopRotation(){
    ArrayList<String> titles=new ArrayList<>(), entries=new ArrayList<>();
    if(enabled("holidays"))for(String h:holidays){if(h!=null&&!h.trim().isEmpty()){
      titles.add("СЬОГОДНІ ВІДЗНАЧАЮТЬ");entries.add(h.trim());}}
    if(enabled("birthdays")){
      Calendar c=Calendar.getInstance();int month=c.get(Calendar.MONTH)+1,day=c.get(Calendar.DAY_OF_MONTH);
      ArrayList<Person> sorted=new ArrayList<>(people);
      Collections.sort(sorted,(a,b)->{int d=Integer.compare(a.day,b.day);return d!=0?d:a.name.compareToIgnoreCase(b.name);});
      for(Person person:sorted)if(person.month==month&&person.day!=day){
        titles.add("ІМЕНИННИКИ МІСЯЦЯ");
        entries.add(birthdayEntry(person,true));
      }
      for(Person person:sorted)if(person.month==month&&person.day==day){
        titles.add("ІМЕНИННИКИ ДНЯ");entries.add(birthdayEntry(person,false));
      }
    }
    if(entries.isEmpty()){
      currentTopSignature="";topCursor=0;
      holidayLabel.setVisibility(View.GONE);holidaySwitcher.setVisibility(View.GONE);return;
    }
    holidayLabel.setVisibility(View.VISIBLE);holidaySwitcher.setVisibility(View.VISIBLE);
    String signature=TextUtils.join("\u001f",titles)+"\u001e"+TextUtils.join("\u001f",entries);
    if(!signature.equals(currentTopSignature)){currentTopSignature=signature;topCursor=0;}
    if(topCursor>=entries.size())topCursor=0;
    String title=titles.get(topCursor),entry=entries.get(topCursor);
    TextView visibleTitle=(TextView)holidayLabel.getCurrentView();
    if(visibleTitle==null||!title.contentEquals(visibleTitle.getText()))holidayLabel.setText(title);
    holidaySwitcher.setText(entry);
    topCursor=(topCursor+1)%entries.size();
  }
  private void updateVisibility(){
    if(bottomPanel!=null)bottomPanel.setVisibility(!inManual()&&!siteOpen&&anyTicker()?View.VISIBLE:View.GONE);
    if(gamesButton!=null)gamesButton.setVisibility(!inManual()&&!siteOpen&&gamesAvailable()&&
      (!screenNewsShowing||getPreferences(0).getBoolean("screen_news_games_button",false))?View.VISIBLE:View.GONE);
    // Keep the current top item until its scheduled rotation.
    if(tickerViewport!=null){handler.removeCallbacks(tickerFrame);tickerText.clearAnimation();tickerRunning=false;currentCategory="";categoryIndex=0;if(anyTicker())tickerViewport.post(this::startTicker);}
  }
  private static class FitVideoView extends VideoView{
    private int videoWidth=0,videoHeight=0;private boolean stretch=false;
    FitVideoView(Context context){super(context);}
    void setVideoDimensions(int w,int h){videoWidth=w;videoHeight=h;requestLayout();}
    void setStretchMode(boolean enabled){stretch=enabled;requestLayout();invalidate();}
    @Override protected void onMeasure(int wSpec,int hSpec){
      int w=MeasureSpec.getSize(wSpec),h=MeasureSpec.getSize(hSpec);
      if(stretch||videoWidth<=0||videoHeight<=0||w<=0||h<=0){setMeasuredDimension(w,h);return;}
      double scale=Math.min((double)w/videoWidth,(double)h/videoHeight);
      setMeasuredDimension(Math.max(1,(int)Math.round(videoWidth*scale)),Math.max(1,(int)Math.round(videoHeight*scale)));
    }
  }
  private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894|1024|512|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}
  private void updateClock(){
    Date now=new Date();clock.setText(new SimpleDateFormat("HH:mm",new Locale("uk","UA")).format(now));
    date.setText(new SimpleDateFormat("EEEE, d MMMM",new Locale("uk","UA")).format(now));
    updateNewYearCountdown();
    checkBirthdays();
    if(!todayKey().equals(holidayDate)){
      holidayDate=todayKey();holidays.clear();holidayIndex=0;
      holidaySwitcher.setCurrentText("Завантажуємо свята…");loadHolidays();
    }
  }
  private void showEmpty(){video.setVisibility(View.GONE);empty.setVisibility(View.VISIBLE);
    empty.setText("Відео ще не додано\n\nУтримуйте верхню панель, щоб вибрати папку Movies/ForestKiosk");}
  private void playCurrent(){
    if(inManual()||siteOpen||screenNewsShowing||birthdayShowing||silenceActive||gameOverlay!=null)return;
    // VideoView requests audio focus while opening a URI, even if its volume is zero.
    // Set the focus policy before showing/opening the local video (including surface recreation).
    configureLocalVideoAudioFocus();
    resumeYoutubeIfHome();
    if(youtubeReplacesBackground()){video.pause();return;}
    if(playlist.isEmpty()){showEmpty();return;}
    video.setVisibility(View.VISIBLE);empty.setVisibility(View.GONE);
    video.setVideoDimensions(0,0);video.setVideoURI(playlist.get(index%playlist.size()));
    video.setOnPreparedListener(mp->{video.setVideoDimensions(mp.getVideoWidth(),mp.getVideoHeight());
      currentVideoPlayer=mp;applyLocalVideoVolume();
      if(activityResumed&&!inManual()&&!youtubeReplacesBackground()&&!siteOpen&&!screenNewsShowing&&!birthdayShowing&&!silenceActive&&gameOverlay==null){video.start();}});
  }
  private void playNext(){
    if(inManual()||youtubeReplacesBackground()||playlist.isEmpty()||siteOpen||screenNewsShowing||birthdayShowing||silenceActive||gameOverlay!=null)return;
    index=(index+1)%playlist.size();lastPosition=0;
    completedVideosSinceNews++;
    int interval=Math.max(1,Math.min(10,getPreferences(0).getInt("screen_news_interval",3)));
    if(!youtubeReplacesBackground()&&getPreferences(0).getBoolean("screen_news_enabled",false)
        &&completedVideosSinceNews>=interval&&!silenceActive&&!birthdayShowing&&gameOverlay==null
        &&!eligibleScreenNews().isEmpty()){
      showScreenNews();
    }else playCurrent();
  }
  // Open the exact article currently displayed between videos.
  private String activeScreenNewsUrl=null;
  private void openDisplayedNews(){
    String articleUrl=activeScreenNewsUrl;
    showSite();
    if(siteOpen&&articleUrl!=null&&articleUrl.startsWith("https://malinapk.net/"))
      web.loadUrl(articleUrl);
  }
  private void showSite(){
    if(inManual()||silenceActive||siteOpen||birthdayShowing)return;
    if(screenNewsShowing){screenNewsShowing=false;handler.removeCallbacks(closeScreenNews);screenNewsPanel.setVisibility(View.GONE);screenNewsPanel.removeAllViews();screenNewsText=null;handler.removeCallbacks(nextNewsPhoto);activeNewsPhotos.clear();activeNewsPhotoView=null;}
    siteOpen=true;syncYoutubePlayback();lastPosition=video.getCurrentPosition();
    if(video.isPlaying())video.pause();videoLayer.setVisibility(View.GONE);
    updateSeasonVisibility();
    applyAlertAppearance(); // Карта прихована, поки відвідувач переглядає сайт.
    bottomPanel.setVisibility(View.GONE);if(gamesButton!=null)gamesButton.setVisibility(View.GONE);web.setVisibility(View.VISIBLE);
    // Верхня панель у режимі сайту непрозора.
    LinearLayout top=topPanel;
    top.setBackgroundColor(0xFF142A20);
    if(web.getUrl()==null||"about:blank".equals(web.getUrl()))web.loadUrl(SITE);
    lastTouch=System.currentTimeMillis();scheduleIdle();
  }
  private void showVideo(){
    if(!siteOpen)return;siteOpen=false;handler.removeCallbacks(idle);
    web.onPause();web.setVisibility(View.GONE);videoLayer.setVisibility(View.VISIBLE);
    updateSeasonVisibility();
    applyAlertAppearance(); // Повертаємо карту лише в режимі відео.
    bottomPanel.setVisibility(anyTicker()?View.VISIBLE:View.GONE);if(gamesButton!=null)gamesButton.setVisibility(gamesAvailable()?View.VISIBLE:View.GONE);
    LinearLayout top=topPanel;
    top.setBackgroundColor(0x99142A20);
    web.loadUrl("about:blank");web.onResume();
    resumeYoutubeIfHome();
    if(!inManual()&&!youtubeReplacesBackground()){if(playlist.isEmpty())showEmpty();else if(lastPosition>0){video.seekTo(lastPosition);video.start();}else playCurrent();}
  }
  private void scheduleIdle(){handler.removeCallbacks(idle);handler.postDelayed(idle,timeout);}
  @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
    if(inManual()&&(e.getActionMasked()==MotionEvent.ACTION_DOWN||e.getActionMasked()==MotionEvent.ACTION_UP))resetManualIdle();
    if(siteOpen&&e.getAction()==MotionEvent.ACTION_DOWN){lastTouch=System.currentTimeMillis();scheduleIdle();}
    if(gameOverlay!=null&&e.getAction()==MotionEvent.ACTION_DOWN)gameLastTouch=System.currentTimeMillis();
    return super.dispatchTouchEvent(e);
  }
  private void chooseDataFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    startActivityForResult(i,PICK_DATA);}
  private void displaySettings(){
    String[] labels={"Кнопка інтерактивних ігор","Іменинники", "Фото на ДН", "Фото на ювілей", "Свята", "Онлайн-новини", "Факти з Excel"};
    String[] keys={"games","birthdays","birthday_photos","jubilee_photos","holidays","news","facts"};
    boolean[] values=new boolean[keys.length];for(int i=0;i<keys.length;i++)values[i]=enabled(keys[i]);
    new GlassBuilder().setTitle("Відображення елементів")
      .setMultiChoiceItems(labels,values,(d,i,checked)->{getPreferences(0).edit().putBoolean(keys[i],checked).apply();updateVisibility();})
      .setPositiveButton("Готово",(d,w)->updateVisibility()).show();
  }
  private void topIntervalSettings(){
    final int[] values={5,10,15,20,25,30};
    String[] labels=new String[values.length];int selected=3;
    for(int i=0;i<values.length;i++){labels[i]=values[i]+" секунд";if(values[i]==topIntervalSeconds())selected=i;}
    new GlassBuilder().setTitle("Час зміни верхньої панелі")
      .setSingleChoiceItems(labels,selected,(dialog,which)->{
        getPreferences(0).edit().putInt("top_interval_seconds",values[which]).apply();
        handler.removeCallbacks(rotateHoliday);
        handler.postDelayed(rotateHoliday,values[which]*1000L);
        dialog.dismiss();
      }).setNegativeButton("Скасувати",null).show();
  }
  private void chooseFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    startActivityForResult(i,PICK_FOLDER);}
  private int gameTimeoutMs(){return getPreferences(0).getInt("game_timeout",60000);}
  private void gameTimeoutSettings(){
    final int[] values={60000,120000,300000};
    String[] labels={"1 хвилина","2 хвилини","5 хвилин"};
    int selected=0;for(int i=0;i<values.length;i++)if(values[i]==gameTimeoutMs())selected=i;
    new GlassBuilder().setTitle("Таймер бездіяльності у грі")
      .setSingleChoiceItems(labels,selected,(d,w)->{getPreferences(0).edit().putInt("game_timeout",values[w]).apply();d.dismiss();})
      .setNegativeButton("Скасувати",null).show();
  }
  private void mainIdleSettings(){
    String[] labels={"30 секунд","1 хвилина","2 хвилини","5 хвилин"};
    int[] values={30000,60000,120000,300000};int selected=0;
    for(int i=0;i<values.length;i++)if(values[i]==timeout)selected=i;
    new GlassBuilder().setTitle("Час бездіяльності")
      .setSingleChoiceItems(labels,selected,(d,w)->{timeout=values[w];getPreferences(0).edit().putInt("timeout",timeout).apply();d.dismiss();})
      .setNegativeButton("Скасувати",null).show();
  }
  private void silenceSettings(){
    LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(22),dp(12),dp(22),dp(10));
    Switch enabledBox=new Switch(glassContext());enabledBox.setText("Увімкнути хвилину мовчання");
    enabledBox.setChecked(getPreferences(0).getBoolean("silence_enabled",true));layout.addView(enabledBox);
    TextView time=new TextView(this);time.setTextColor(Color.DKGRAY);time.setTextSize(21);
    String saved=getPreferences(0).getString("silence_time","09:00");time.setText("Час початку: "+saved);
    time.setPadding(0,dp(18),0,dp(18));layout.addView(time);
    final String[] chosen={saved};
    time.setOnClickListener(v->{String[] parts=chosen[0].split(":");
      showGlassPicker(new TimePickerDialog(glassContext(),(picker,h,m)->{chosen[0]=String.format(Locale.US,"%02d:%02d",h,m);time.setText("Час початку: "+chosen[0]);},
        Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),true));});
    TextView info=new TextView(this);info.setText("Тривалість: 60 секунд\nНа весь екран з’являється пам’ятне зображення, лунає цокання. Інші звуки MalinForest призупиняються.");
    info.setTextColor(Color.DKGRAY);layout.addView(info);
    new GlassBuilder().setTitle("Хвилина мовчання").setView(layout)
      .setNegativeButton("Скасувати",null).setPositiveButton("Зберегти",(d,w)->{
        getPreferences(0).edit().putBoolean("silence_enabled",enabledBox.isChecked()).putString("silence_time",chosen[0]).apply();
        checkSilence();
      }).show();
  }
  private void checkSilence(){
    Calendar now=Calendar.getInstance();String today=todayKey();
    String[] parts=getPreferences(0).getString("silence_time","09:00").split(":");
    int start=Integer.parseInt(parts[0])*60+Integer.parseInt(parts[1]);
    int current=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
    boolean within=getPreferences(0).getBoolean("silence_enabled",true)&&current==start;
    // An actual scheduled minute always preempts a manual preview, including manual silence.
    if(inManual()){
      if(within&&!today.equals(lastSilenceDay)){
        finishManual(false);restoreAfterScheduledSilence=true;startSilence(today);
      }
      return;
    }
    if(silenceActive){if(!within||!today.equals(lastSilenceDay))endSilence();return;}
    if(within&&!today.equals(lastSilenceDay))startSilence(today);
  }
  private void startSilence(String today){
    if(root==null)return;
    if(manualDialog!=null){manualDialog.dismiss();manualDialog=null;}
    if(manualMode!=MANUAL_SILENCE)lastSilenceDay=today;
    silenceActive=true;syncYoutubePlayback();
    if(screenNewsShowing)finishScreenNews();
    updateSeasonVisibility();
    applyAlertAppearance();
    silencePausedBirthday=birthdayMusic!=null;
    if(birthdayMusic!=null)try{birthdayMusic.pause();}catch(Exception ignored){}
    if(video!=null&&video.isPlaying())video.pause();
    if(gameSound!=null)try{gameSound.pause();}catch(Exception ignored){}
    if(web!=null)web.onPause();
    silenceOverlay=new FrameLayout(this);silenceOverlay.setBackgroundColor(Color.BLACK);
    if(inManual())silenceOverlay.setClickable(true);
    ImageView image=new ImageView(this);
    Uri customImage=gameFile("silence.png");
    if(customImage!=null)try{image.setImageURI(customImage);}catch(Exception ignored){image.setImageResource(R.drawable.silence_memorial);}
    else image.setImageResource(R.drawable.silence_memorial);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    silenceOverlay.addView(image,new FrameLayout.LayoutParams(-1,-1));
    FrameLayout.LayoutParams silenceParams=new FrameLayout.LayoutParams(-1,-1);
    if(manualMode==MANUAL_SILENCE)silenceParams.bottomMargin=dp(64);
    root.addView(silenceOverlay,silenceParams);
    if(topPanel!=null){topPanel.setVisibility(View.VISIBLE);topPanel.bringToFront();}
    try{
      Uri customSound=gameFile("silence.mp3");
      if(customSound!=null){
        try{silenceSound=new MediaPlayer();silenceSound.setDataSource(this,customSound);silenceSound.prepare();}
        catch(Exception e){stopSilenceSound();silenceSound=MediaPlayer.create(this,R.raw.silence_tick);}
      }else silenceSound=MediaPlayer.create(this,R.raw.silence_tick);
      if(silenceSound!=null){silenceSound.setLooping(true);float v=getPreferences(0).getInt("silence_volume",50)/100f;
        silenceSound.setVolume(v,v);silenceSound.start();}}
    catch(Exception ignored){stopSilenceSound();}
  }
  private void stopSilenceSound(){if(silenceSound!=null){try{silenceSound.stop();}catch(Exception ignored){}
    try{silenceSound.release();}catch(Exception ignored){}silenceSound=null;}}
  private void endSilence(){
    if(!silenceActive)return;silenceActive=false;stopSilenceSound();
    updateSeasonVisibility();
    if(silenceOverlay!=null){root.removeView(silenceOverlay);silenceOverlay=null;}
    applyAlertAppearance();
    if(web!=null)web.onResume();
    if(restoreAfterScheduledSilence){restoreAfterScheduledSilence=false;updateVisibility();}
    if(silencePausedBirthday&&birthdayMusic!=null)try{birthdayMusic.start();}catch(Exception ignored){}
    silencePausedBirthday=false;
    if(gameSound!=null)try{gameSound.start();}catch(Exception ignored){}
    resumeYoutubeIfHome();
    if(!inManual()&&!youtubeReplacesBackground()&&!siteOpen&&!birthdayShowing&&video!=null&&!playlist.isEmpty())try{video.start();}catch(Exception ignored){}
  }
  private void volumeSettings(){
    LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(22),dp(12),dp(22),dp(8));
    String[] names={"Відео","Ігри","Привітання","Хвилина мовчання","Новорічні відео YouTube"};
    String[] keys={"video_volume","game_volume","birthday_volume","silence_volume","new_year_youtube_volume"};
    int[] defaults={getPreferences(0).getBoolean("sound",false)?100:0,70,50,50,70};
    SeekBar[] bars=new SeekBar[keys.length];
    for(int i=0;i<keys.length;i++){
      final int slot=i;
      TextView label=new TextView(this);label.setTextColor(Color.DKGRAY);
      int value=getPreferences(0).getInt(keys[i],defaults[i]);
      label.setText(names[i]+" — "+value+"%");layout.addView(label);
      SeekBar bar=new SeekBar(glassContext());bar.setMax(100);bar.setProgress(value);bars[i]=bar;layout.addView(bar);
      bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
        public void onProgressChanged(SeekBar b,int progress,boolean user){label.setText(names[slot]+" — "+progress+"%");}
        public void onStartTrackingTouch(SeekBar b){}
        public void onStopTrackingTouch(SeekBar b){}
      });
    }
    new GlassBuilder().setTitle("Регулювання звуку").setView(layout)
      .setNegativeButton("Скасувати",null).setPositiveButton("Зберегти",(d,w)->{
        android.content.SharedPreferences.Editor edit=getPreferences(0).edit();
        for(int i=0;i<keys.length;i++)edit.putInt(keys[i],bars[i].getProgress());edit.apply();
        youtubeCommand("if(window.setVideoVolume)window.setVideoVolume("+bars[4].getProgress()+")");
        applyLocalVideoVolume();
        if(silenceSound!=null){float v=bars[3].getProgress()/100f;try{silenceSound.setVolume(v,v);}catch(Exception ignored){}}
        if(birthdayMusic!=null){float v=bars[2].getProgress()/100f;
          try{birthdayMusic.setVolume(v,v);}catch(Exception ignored){}}
      }).show();
  }
  private void stopGameSound(){if(gameSound!=null){try{gameSound.stop();}catch(Exception ignored){}
    try{gameSound.release();}catch(Exception ignored){}gameSound=null;}}
  private void playGameSound(boolean correct){
    stopGameSound();if(silenceActive)return;
    String name=correct?"correct.mp3":"wrong.mp3";
    try{
      MediaPlayer mp=new MediaPlayer();gameSound=mp;
      try(android.content.res.AssetFileDescriptor afd=getAssets().openFd("Games/"+name)){
        mp.setDataSource(afd.getFileDescriptor(),afd.getStartOffset(),afd.getLength());
      }catch(Exception assetError){
        // The compressed-asset fallback still works with no external folder.
        mp.reset();
        try{
          File cached=new File(getCacheDir(),"mf_game_"+name);
          try(InputStream in=getAssets().open("Games/"+name);FileOutputStream out=new FileOutputStream(cached)){
            byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
          }
          mp.setDataSource(cached.getAbsolutePath());
        }catch(Exception bundledError){
          Uri file=gameFile("Games",name);if(file==null){stopGameSound();return;}
          mp.reset();mp.setDataSource(this,file);
        }
      }
      float v=getPreferences(0).getInt("game_volume",70)/100f;mp.setVolume(v,v);
      mp.setOnCompletionListener(done->{if(gameSound==done)stopGameSound();});
      mp.prepare();mp.start();
    }catch(Exception ex){stopGameSound();}
  }

  // Незалежні вебкарти: джерело вибирає користувач, без автоматичних звукових сигналів.
  private static final String[] ALERT_SOURCE_NAMES={
    "Alerts.in.ua — спрощена (рекомендовано)",
    "UkraineAlarm — офіційна карта",
    "DIMAP.LIVE — повна",
    "DIMAP.LIVE — Україна (спрощена)",
    "DIMAP.LIVE — Житомирська область"
  };
  private static final String[] ALERT_SOURCE_URLS={
    "https://alerts.in.ua/lite",
    "https://map.ukrainealarm.com/",
    "https://dimap.live/",
    "https://dimap.live/?clean=1&sound=0&theme=day",
    "https://dimap.live/?region=zhytomyr&clean=1&auto=1&mask=0&sound=0&theme=day"
  };
  private static boolean isCleanDimapSource(int source){return source==3||source==4;}
  private int alertSource(){
    android.content.SharedPreferences prefs=getPreferences(0);
    if(!prefs.getBoolean("alert_sources_v2",false)){
      int old=prefs.getInt("alert_source",0);
      prefs.edit().putInt("alert_source",old==2?1:old==5?2:0).putBoolean("alert_sources_v2",true).apply();
    }
    return Math.max(0,Math.min(ALERT_SOURCE_URLS.length-1,prefs.getInt("alert_source",0)));
  }
  private int dimapZoom(){return Math.max(0,Math.min(2,getPreferences(0).getInt("dimap_zoom",0)));}
  private static final String ALERT_MUTE_JS=
      "(function(){\n" +
      " if(window.__mfAudioMuted)return;window.__mfAudioMuted=true;\n" +
      " function mute(e){if(e&&typeof e.muted==='boolean'){e.muted=true;e.defaultMuted=true;}}\n" +
      " try{var p=HTMLMediaElement.prototype,play=p.play;p.play=function(){mute(this);return play.apply(this,arguments);};\n" +
      " document.addEventListener('play',function(e){mute(e.target);},true);\n" +
      " document.addEventListener('volumechange',function(e){if(e.target&&!e.target.muted)mute(e.target);},true);\n" +
      " function scan(){document.querySelectorAll('audio,video').forEach(mute);}\n" +
      " scan();new MutationObserver(scan).observe(document,{childList:true,subtree:true});}catch(e){}\n" +
      " try{var original=AudioNode.prototype.connect, gains=new WeakMap();AudioNode.prototype.connect=function(dest){\n" +
      "  if(dest&&this.context&&dest===this.context.destination){var gain=gains.get(this.context);if(!gain){gain=this.context.createGain();gain.gain.value=0;original.call(gain,dest);gains.set(this.context,gain);}var args=Array.prototype.slice.call(arguments);args[0]=gain;original.apply(this,args);return dest;}return original.apply(this,arguments);};}catch(e){}\n" +
      "})();\n";
  private static final String DIMAP_ZOOM_JS=
      "(function(){\n" +
      " if(window.__mfZoomInstalled)return;window.__mfZoomInstalled=true;\n" +
      " var mode=MF_MODE, done=false, found=null, started=Date.now();\n" +
      " var views=[{lat:48.5,lon:31.2,z:5},{lat:50.65,lon:28.65,z:7},{lat:50.77,lon:29.24,z:9}];\n" +
      " var target=views[mode];if(!target)return;\n" +
      " function isMap(m){try{return m&&typeof m.getCenter==='function'&&typeof m.getZoom==='function'&&(typeof m.jumpTo==='function'||typeof m.setView==='function');}catch(e){return false;}}\n" +
      " function apply(m){if(done||!isMap(m))return false;found=m;try{\n" +
      "  if(typeof m.jumpTo==='function'){if(typeof m.loaded==='function'&&!m.loaded()&&typeof m.isStyleLoaded==='function'&&!m.isStyleLoaded())return false;\n" +
      "   if(mode===0&&typeof m.fitBounds==='function'){m.fitBounds([[22.0,44.2],[40.4,52.5]],{padding:8,duration:0,maxZoom:5});}\n" +
      "   else m.jumpTo({center:[target.lon,target.lat],zoom:target.z});}\n" +
      "  else {if(!m._loaded)return false;\n" +
      "   if(mode===0&&typeof m.fitBounds==='function'){m.fitBounds([[44.2,22.0],[52.5,40.4]],{padding:[8,8],animate:false,maxZoom:5});}\n" +
      "   else m.setView([target.lat,target.lon],target.z,{animate:false});}\n" +
      "  done=true;return true;\n" +
      " }catch(e){return false;}}\n" +
      " function hook(lib){try{if(!lib||!lib.Map||!lib.Map.prototype)return;var p=lib.Map.prototype;if(p.__mfZoomHook)return;\n" +
      "  var method=typeof p.fire==='function'?'fire':null;if(!method)return;var old=p[method];\n" +
      "  p[method]=function(){if(!done&&isMap(this)&&!found)found=this;return old.apply(this,arguments);};\n" +
      "  Object.defineProperty(p,'__mfZoomHook',{value:true,configurable:true});\n" +
      " }catch(e){}}\n" +
      " function watch(name){try{var d=Object.getOwnPropertyDescriptor(window,name);if(d){hook(window[name]);return;}var value;\n" +
      "  Object.defineProperty(window,name,{configurable:true,enumerable:true,get:function(){return value;},set:function(v){value=v;hook(v);}});\n" +
      " }catch(e){}}\n" +
      " ['maplibregl','mapboxgl','L'].forEach(watch);\n" +
      " function inspect(){if(done)return;['maplibregl','mapboxgl','L'].forEach(function(k){hook(window[k]);});if(apply(found))return;\n" +
      "  var keys=Object.getOwnPropertyNames(window);for(var i=0;i<keys.length;i++){try{var d=Object.getOwnPropertyDescriptor(window,keys[i]);if(d&&'value' in d&&isMap(d.value)&&apply(d.value))return;}catch(e){}}\n" +
      " }\n" +
      " var searchInput=null,searchAt=0;\n" +
      " function searchFallback(){if(done||mode!==2||Date.now()-started<6500)return;\n" +
      "  if(!searchInput){var inputs=document.querySelectorAll('input');for(var i=0;i<inputs.length;i++){var p=(inputs[i].placeholder||'').trim();if(/^(пошук|search)(?:\\s|…|\\.|$)/i.test(p)){searchInput=inputs[i];break;}}\n" +
      "   if(!searchInput)return;try{searchInput.focus();var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(searchInput,'Малин');searchInput.dispatchEvent(new Event('input',{bubbles:true}));searchAt=Date.now();}catch(e){}return;}\n" +
      "  if(Date.now()-searchAt<500)return;\n" +
      "  var candidates=document.querySelectorAll('[role=option],button,li,[role=button],a');for(var j=0;j<candidates.length;j++){var el=candidates[j],t=(el.textContent||'').trim();if(t.length>120||!/^Малин(?:\\s|,|$)/i.test(t)||!/Житомир|Коростен/i.test(t))continue;try{el.click();done=true;searchInput.blur();return;}catch(e){}}\n" +
      " }\n" +
      " var timer=setInterval(function(){inspect();if(!done&&mode===2)searchFallback();if(done||Date.now()-started>18000){clearInterval(timer);if(!done&&searchInput){try{var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(searchInput,'');searchInput.dispatchEvent(new Event('input',{bubbles:true}));searchInput.blur();}catch(e){}}}},400);\n" +
      "})();\n";
  private String dimapZoomScript(){return DIMAP_ZOOM_JS.replace("MF_MODE",String.valueOf(dimapZoom()));}
  private void configureAlertAudio(){
    try{
      if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MUTE_AUDIO)){
        androidx.webkit.WebViewCompat.setAudioMuted(alertWeb,true);alertNativeMute=true;
      }
    }catch(Exception ignored){}
    if(!alertNativeMute){
      try{if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
        androidx.webkit.WebViewCompat.addDocumentStartJavaScript(alertWeb,ALERT_MUTE_JS,
          new HashSet<String>(Arrays.asList("https://alerts.in.ua","https://map.ukrainealarm.com","https://dimap.live","https://www.dimap.live")));
      }catch(Exception ignored){}
    }
  }
  private void configureDimapZoom(int source){
    try{
      if(alertZoomScript!=null){alertZoomScript.remove();alertZoomScript=null;}
      if(source==2&&androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
        alertZoomScript=androidx.webkit.WebViewCompat.addDocumentStartJavaScript(alertWeb,dimapZoomScript(),
          new HashSet<String>(Arrays.asList("https://dimap.live","https://www.dimap.live")));
    }catch(Exception ignored){}
  }
  private void cleanAlertMap(WebView view,String url){
    if(url==null)return;
    Uri uri=Uri.parse(url);String host=uri.getHost();
    if(!"https".equals(uri.getScheme()) || !("alerts.in.ua".equals(host)||"map.ukrainealarm.com".equals(host)||"dimap.live".equals(host)||"www.dimap.live".equals(host)))return;
    // DIMAP clean mode uses the website's own controls and regional framing.
    if(isCleanDimapSource(alertLoadedSource)&&("dimap.live".equals(host)||"www.dimap.live".equals(host))){
      if(!alertNativeMute)view.evaluateJavascript(ALERT_MUTE_JS,null);
      return;
    }
    String js="(function(){if(document.getElementById('mf-map-clean'))return;"+
      "var st=document.createElement('style');st.id='mf-map-clean';"+
      "st.textContent='header,nav,[role=navigation],.leaflet-control-zoom,.maplibregl-ctrl-zoom-in,.maplibregl-ctrl-zoom-out,.mapboxgl-ctrl-zoom-in,.mapboxgl-ctrl-zoom-out,.maplibregl-ctrl-geolocate,.mapboxgl-ctrl-geolocate,.leaflet-control-locate{display:none!important}';"+
      "(document.head||document.documentElement).appendChild(st);"+
      "function clean(){var nodes=document.querySelectorAll('button,[role=button]');for(var i=0;i<nodes.length;i++){var e=nodes[i];var t=[e.getAttribute('aria-label'),e.getAttribute('title'),e.textContent].join(' ').trim();"+
      "if(/^(\\+|−|–|-)$/.test(t)||/пошук|геолокац|налаштування|підтримка|знімок|скриншот|zoom in|zoom out|search|geolocate|settings|screenshot/i.test(t)){if(!e.closest('[role=alert],.leaflet-popup,.maplibregl-popup,.mapboxgl-popup'))e.style.setProperty('display','none','important');}}}"+
      "clean();new MutationObserver(clean).observe(document.documentElement,{childList:true,subtree:true});})();";
    if(!alertNativeMute)view.evaluateJavascript(ALERT_MUTE_JS,null);
    view.evaluateJavascript(js,null);
    if("dimap.live".equals(host)||"www.dimap.live".equals(host)){
      view.evaluateJavascript(dimapZoomScript(),null);
      dismissDimapSupport(view);
      hideDimapControls(view);
    }
  }
  // Hide only DIMAP toolbar controls; preserve map and warning content.
  private void hideDimapControls(WebView view){
    String js=
      "(function(){\n" +
      "  if(window.__mfDimapControls)return;\n" +
      "  window.__mfDimapControls=true;\n" +
      "  var protectedArea='[role=\"alert\"],[role=\"alertdialog\"],[role=\"dialog\"],dialog,.leaflet-popup,.maplibregl-popup,.mapboxgl-popup,.leaflet-marker-icon,.maplibregl-marker,.mapboxgl-marker';\n" +
      "  var named=/(?:^|\\s)(?:zoom\\s*(?:in|out|plus|minus)|zoom[+-]|(?:map\\s*)?geolocat(?:e|ion)|(?:map\\s*)?locate(?:\\s*(?:me|user))?|(?:map\\s*)?center(?:ing)?|(?:map\\s*)?centre|(?:map\\s*)?recenter|(?:map\\s*)?gps|screenshot|screen\\s*shot|(?:map\\s*)?camera|(?:take\\s*)?photo|capture\\s*(?:map|screen)|chevron\\s*down|(?:header|toolbar|menu)\\s*(?:toggle|collapse|expand)|наблизити|віддалити|збільшити\\s*масштаб|зменшити\\s*масштаб|центрувати|геолокація|моє\\s*місце|моя\\s*локація|знімок\\s*карти|скриншот|скріншот|фотоапарат|згорнути\\s*(?:меню|панель)|розгорнути\\s*(?:меню|панель))(?:\\s|$)/i;\n" +
      "  var additional=/(?:^|\\s)(?:tv(?:\\s*(?:mode|button|btn|toggle|icon))?|television|fullscreen|full\\s*screen|(?:enter|exit)\\s*full\\s*screen|maximize(?:\\s*2)?|minimize(?:\\s*2)?|expand|crosshair|locate\\s*fixed|target\\s*icon|my\\s*location|my\\s*city|center\\s*map|map\\s*center|news(?:\\s*(?:feed|button|btn|toggle|icon))?|newspaper|feed\\s*(?:button|btn|toggle|icon)|notification\\s*feed|режим\\s*телевізора|повний\\s*екран|на\\s*весь\\s*екран|моє\\s*місто|стрічка\\s*(?:новин|повідомлень)|показати\\s*стрічку|новини|центрувати)(?:\\s|$)/i;\n" +
      "  function normalize(s){return (s||'').replace(/([a-z])([A-Z])/g,'$1 $2').replace(/[_-]+/g,' ').trim();}\n" +
      "  function clean(){\n" +
      "    var buttons=document.querySelectorAll('button,[role=\"button\"],a[title],a[aria-label],[tabindex][title],[tabindex][aria-label],[title][onclick],[aria-label][onclick]');\n" +
      "    for(var i=0;i<buttons.length;i++){\n" +
      "      var b=buttons[i];\n" +
      "      if(b.closest(protectedArea)||b.hasAttribute('data-mf-dimap-control'))continue;\n" +
      "      var r=b.getBoundingClientRect();\n" +
      "      if(r.width<14||r.height<14||r.width>120||r.height>100)continue;\n" +
      "      var right=r.right>=window.innerWidth*0.78, left=r.left<=window.innerWidth*0.16;\n" +
      "      var text=(b.textContent||'').trim();\n" +
      "      var svg=b.querySelector('svg');\n" +
      "      var attrs=[b.id,b.getAttribute('class'),b.getAttribute('aria-label'),b.getAttribute('title'),b.getAttribute('data-tooltip'),svg&&svg.getAttribute('class'),svg&&svg.getAttribute('data-icon'),svg&&svg.getAttribute('aria-label')];\n" +
      "      if(svg){var use=svg.querySelector('use');if(use)attrs.push(use.getAttribute('href')||use.getAttribute('xlink:href'));}\n" +
      "      var meta=attrs.map(normalize).join(' ');\n" +
      "      var hide=(right||left)&&(named.test(meta)||named.test(text)||additional.test(meta)||additional.test(text)||(right&&/^[+＋−–—-]$/.test(text)));\n" +

      "      // SVG-only toolbar controls sometimes have no accessible name.\n" +
      "      if(!hide&&svg&&(right||left)&&(!text||/^\\d{1,3}$/.test(text)||/^TV$/i.test(text))&&r.width<=85&&r.height<=85){\n" +
      "        var circles=svg.querySelectorAll('circle'), lines=svg.querySelectorAll('line'), poly=svg.querySelectorAll('polyline');\n" +
      "        var paths=Array.from(svg.querySelectorAll('path')).map(function(p){return (p.getAttribute('d')||'').replace(/,/g,' ').replace(/\\s+/g,' ').trim();});\n" +
      "        var plusMinus=paths.length>0&&paths.length<=2&&paths.every(function(d){return /^M\\s*[-\\d.]+\\s*[-\\d.]+\\s*[hHvV]\\s*[-\\d.]+\\s*$/i.test(d);});\n" +
      "        var crosshair=circles.length>0&&(lines.length>=2||paths.length>=2)&&r.top<window.innerHeight*0.8;\n" +
      "        var camera=circles.length===1&&svg.querySelector('rect,path')&&r.top<window.innerHeight*0.18;\n" +
      "        var chevron=r.top<window.innerHeight*0.18&&poly.length===1&&poly[0].getAttribute('points')&&/^\\s*6[, ]+9\\s+12[, ]+15\\s+18[, ]+9\\s*$/.test(poly[0].getAttribute('points'));\n" +
      "        var rects=svg.querySelectorAll('rect'), svgText=(svg.textContent||'').trim();\n" +
      "        var pathText=paths.join(' ').toLowerCase();\n" +
      "        var tv=/^TV$/i.test(text)||/^TV$/i.test(svgText)||(/\\btv\\b/i.test(meta));\n" +
      "        // Common fullscreen corner paths (Lucide/Feather/Material); only right toolbar.\n" +
      "        var fullscreen=paths.length>=4&&paths.length<=8&&paths.filter(function(d){return /[hHlL]/.test(d)&&/[vVlL]/.test(d);}).length>=4;\n" +
      "        var target=circles.length>=2||(circles.length>=1&&paths.length+lines.length>=3);\n" +
      "        // Newspaper/feed icon: a bordered panel with multiple short lines or a known icon name.\n" +
      "        var feed=(rects.length>=1&&paths.length+lines.length>=2)||(/newspaper|news feed|feed toggle/i.test(meta));\n" +
      "        // Some icon buttons contain a badge, but do not hide it separately or touch map overlays.\n" +
      "        hide=(right&&(plusMinus||crosshair||camera||chevron||tv||fullscreen||target))||(left&&feed);\n" +

      "      }\n" +
      "      if(hide){b.setAttribute('data-mf-dimap-control','1');b.style.setProperty('display','none','important');}\n" +
      "    }\n" +
      "  }\n" +
      "  clean();\n" +
      "  window.setInterval(clean,750);\n" +
      "})();\n";
    view.evaluateJavascript(js,null);
  }
  // Close only the DIMAP donation prompt via its own opt-out and close controls.
  private void dismissDimapSupport(WebView view){
    String js=
      "(function(){\n"+
      "  if(window.__mfDimapSupportDismiss)return;\n"+
      "  window.__mfDimapSupportDismiss=true;\n"+
      "  function visible(e){\n"+
      "    if(!e || !e.isConnected || !e.getClientRects().length)return false;\n"+
      "    var r=e.getBoundingClientRect();\n"+
      "    if(r.width<=0 || r.height<=0 || r.bottom<=0 || r.right<=0 || r.top>=window.innerHeight || r.left>=window.innerWidth)return false;\n"+
      "    for(var p=e;p && p.nodeType===1;p=p.parentElement){\n"+
      "      var s=getComputedStyle(p);\n"+
      "      if(s.display==='none'||s.visibility==='hidden'||s.opacity==='0'||p.getAttribute('aria-hidden')==='true')return false;\n"+
      "    }\n"+
      "    return true;\n"+
      "  }\n"+
      "  function closeButton(panel){\n"+
      "    var list=panel.querySelectorAll('button,[role=\"button\"],a');\n"+
      "    for(var i=0;i<list.length;i++){\n"+
      "      var b=list[i], t=(b.textContent||'').trim();\n"+
      "      var a=((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')).trim();\n"+
      "      if(visible(b)&&(/^[×✕✖хx]$/i.test(t)||/^(закрити|close|dismiss)$/i.test(a)))return b;\n"+
      "    }\n"+
      "    return null;\n"+
      "  }\n"+
      "  var lastPanel=null,lastTry=0;\n"+
      "  function dismiss(){\n"+
      "    if(!document.body)return;\n"+
      "    var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);\n"+
      "    var n;\n"+
      "    while((n=walker.nextNode())){\n"+
      "      if(n.nodeValue.trim()!=='Підтримайте DIMAP'||!visible(n.parentElement))continue;\n"+
      "      var panel=n.parentElement;\n"+
      "      for(var depth=0;panel&&panel!==document.body&&depth<8;depth++,panel=panel.parentElement){\n"+
      "        var t=panel.textContent||'';\n"+
      "        if(!/Більше не показувати|преміум-підписок/.test(t)||!/Підтримати/.test(t))continue;\n"+
      "        var close=closeButton(panel);\n"+
      "        if(!close)continue;\n"+
      "        if(panel===lastPanel&&Date.now()-lastTry<2000)return;\n"+
      "        lastPanel=panel;lastTry=Date.now();\n"+
      "        var inputs=panel.querySelectorAll('input[type=\"checkbox\"]');\n"+
      "        for(var j=0;j<inputs.length;j++){\n"+
      "          var c=inputs[j];\n"+
      "          var labels=c.labels?Array.from(c.labels):[];\n"+
      "          var labelText=labels.map(function(l){return l.textContent;}).join(' ');\n"+
      "          var own=(c.getAttribute('aria-label')||'')+' '+labelText;\n"+
      "          if(!c.disabled&&!c.checked&&(/Більше не показувати/.test(own)||(inputs.length===1&&/Більше не показувати/.test(t)))){c.click();break;}\n"+
      "        }\n"+
      "        if(visible(close))close.click();\n"+
      "        return;\n"+
      "      }\n"+
      "    }\n"+
      "  }\n"+
      "  dismiss();window.setInterval(dismiss,750);\n"+
      "})();\n";
    view.evaluateJavascript(js,null);
  }
  private void loadAlertSource(){loadAlertSource(false);}
  private void loadAlertSource(boolean force){
    if(alertWeb==null)return;
    int selected=alertSource(),zoom=selected==2?dimapZoom():-1;
    if(alertCaption!=null)alertCaption.setText("Карта тривог · "+ALERT_SOURCE_NAMES[selected]);
    if(force||selected!=alertLoadedSource||zoom!=alertLoadedZoom||alertWeb.getUrl()==null){
      alertWeb.stopLoading();configureDimapZoom(selected);
      alertLoadedSource=selected;alertLoadedZoom=zoom;
      alertWeb.loadUrl(ALERT_SOURCE_URLS[selected]);
    }
  }
  private int alertInterval(){return getPreferences(0).getInt("alert_interval",30);}
  private final Runnable alertRefresh=new Runnable(){@Override public void run(){
    if(alertInterval()>0 && alertWeb!=null && alertTile!=null && alertTile.getVisibility()==View.VISIBLE){
      if(isCleanDimapSource(alertLoadedSource))alertWeb.loadUrl(ALERT_SOURCE_URLS[alertLoadedSource]);
      else alertWeb.reload();
      handler.postDelayed(this,Math.max(10,alertInterval())*1000L);
    }
  }};
  private FrameLayout.LayoutParams alertLayout(){
    android.content.SharedPreferences prefs=getPreferences(0);
    int w=dp(prefs.getInt("alert_width",340)),h=dp(prefs.getInt("alert_height",245));
    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(w,h,Gravity.TOP|Gravity.LEFT);
    lp.leftMargin=dp(prefs.getInt("alert_x",12));lp.topMargin=dp(prefs.getInt("alert_y",105));return lp;
  }
  private void alertSaveBounds(){
    if(alertTile==null)return;
    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)alertTile.getLayoutParams();
    getPreferences(0).edit().putInt("alert_width",Math.round(lp.width/getResources().getDisplayMetrics().density))
      .putInt("alert_height",Math.round(lp.height/getResources().getDisplayMetrics().density))
      .putInt("alert_x",Math.round(lp.leftMargin/getResources().getDisplayMetrics().density))
      .putInt("alert_y",Math.round(lp.topMargin/getResources().getDisplayMetrics().density)).apply();
  }
  // The edit handles are enabled only by the protected map settings, never by touching the map.
  private void startAlertEditing(){
    if(!activityResumed||alertTile==null||alertTile.getVisibility()!=View.VISIBLE){
      Toast.makeText(this,"Для редагування карта має бути видимою на головному екрані.",Toast.LENGTH_LONG).show();return;
    }
    handler.removeCallbacks(alertEditTick);
    alertEditing=true;alertEditDeadline=SystemClock.elapsedRealtime()+ALERT_EDIT_DURATION_MS;
    alertMoveHandle.setVisibility(View.VISIBLE);alertResizeHandle.setVisibility(View.VISIBLE);alertFinishHandle.setVisibility(View.VISIBLE);
    alertMoveHandle.bringToFront();alertResizeHandle.bringToFront();alertFinishHandle.bringToFront();
    alertEditTick.run();
    Toast.makeText(this,"Перетягніть ✥ для переміщення або ↘ для зміни розміру. Режим вимкнеться через 1 хв.",Toast.LENGTH_LONG).show();
  }
  private void stopAlertEditing(boolean notify){
    handler.removeCallbacks(alertEditTick);
    if(!alertEditing)return;
    alertEditing=false;alertEditDeadline=0;
    alertSaveBounds();
    if(alertMoveHandle!=null)alertMoveHandle.setVisibility(View.GONE);
    if(alertResizeHandle!=null)alertResizeHandle.setVisibility(View.GONE);
    if(alertFinishHandle!=null)alertFinishHandle.setVisibility(View.GONE);
    if(screenNewsShowing)handler.post(()->updateNewsTextFlow());
    if(notify)Toast.makeText(this,"Розміщення та розмір карти збережено",Toast.LENGTH_SHORT).show();
  }
  private void setupAlertTile(){
    alertTile=new FrameLayout(this);alertTile.setClipChildren(true);
    alertWeb=new WebView(this);alertWeb.getSettings().setJavaScriptEnabled(true);
    alertWeb.getSettings().setDomStorageEnabled(true);
    configureAlertAudio();
    alertWeb.setWebViewClient(new WebViewClient(){
      @Override public void onPageFinished(WebView view,String url){
        super.onPageFinished(view,url);cleanAlertMap(view,url);
      }
    });
    alertTile.addView(alertWeb,new FrameLayout.LayoutParams(-1,-1));
    alertCaption=label("Карта повітряних тривог",11,true);
    alertCaption.setGravity(Gravity.CENTER);alertCaption.setBackgroundColor(0xB9000000);
    alertTile.addView(alertCaption,new FrameLayout.LayoutParams(-1,dp(27),Gravity.BOTTOM));
    TextView edit=label("✥",24,true);edit.setGravity(Gravity.CENTER);edit.setBackground(bg(0xDD355A48,8));
    FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.RIGHT);
    alertTile.addView(edit,ep);edit.setVisibility(View.GONE);
    TextView resize=label("↘",24,true);resize.setGravity(Gravity.CENTER);resize.setBackground(bg(0xDD355A48,8));
    alertTile.addView(resize,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.BOTTOM|Gravity.RIGHT));resize.setVisibility(View.GONE);
    edit.setContentDescription("Перемістити карту");resize.setContentDescription("Змінити розмір карти");
    TextView finish=label("Готово · 60 с",13,true);finish.setGravity(Gravity.CENTER);
    finish.setPadding(dp(8),0,dp(8),0);finish.setBackground(bg(0xF0355A48,8));
    alertTile.addView(finish,new FrameLayout.LayoutParams(-2,dp(38),Gravity.TOP|Gravity.LEFT));finish.setVisibility(View.GONE);
    finish.setOnClickListener(v->stopAlertEditing(true));
    alertMoveHandle=edit;alertResizeHandle=resize;alertFinishHandle=finish;
    View.OnTouchListener move=new View.OnTouchListener(){float sx,sy;int x,y,w,h;
      @Override public boolean onTouch(View v,MotionEvent e){if(!alertEditing)return false;
        if(SystemClock.elapsedRealtime()>=alertEditDeadline){stopAlertEditing(true);return true;}
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)alertTile.getLayoutParams();
        if(e.getAction()==MotionEvent.ACTION_DOWN){sx=e.getRawX();sy=e.getRawY();x=lp.leftMargin;y=lp.topMargin;w=lp.width;h=lp.height;return true;}
        if(e.getAction()==MotionEvent.ACTION_MOVE){int dx=(int)(e.getRawX()-sx),dy=(int)(e.getRawY()-sy);
          if(v==resize){float ratio=(float)Math.max(1,w)/Math.max(1,h);
            int maxW=root.getWidth()-lp.leftMargin,maxH=root.getHeight()-lp.topMargin;
            if(maxW<1||maxH<1)return true;
            int limit=Math.max(1,Math.min(maxW,Math.round(maxH*ratio)));
            int delta=Math.abs(dx)>=Math.abs(dy*ratio)?dx:Math.round(dy*ratio);
            int nw=Math.min(limit,Math.max(dp(220),w+delta));
            int nh=Math.max(1,Math.min(maxH,Math.round(nw/ratio)));
            lp.width=nw;lp.height=nh;
          }else{lp.leftMargin=Math.max(0,Math.min(root.getWidth()-lp.width,x+dx));lp.topMargin=Math.max(0,Math.min(root.getHeight()-lp.height,y+dy));}
          alertTile.setLayoutParams(lp);if(screenNewsShowing)handler.post(()->updateNewsTextFlow());return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){alertSaveBounds();if(screenNewsShowing)handler.post(()->updateNewsTextFlow());return true;}return true;
      }};
    edit.setOnTouchListener(move);resize.setOnTouchListener(move);
    // Deliberately no long-press edit listener on alertTile or alertWeb.
    root.addView(alertTile,alertLayout());
    applyAlertAppearance();
    loadAlertSource();
  }
  private void applyAlertAppearance(){
    if(alertTile==null)return;
    boolean show=getPreferences(0).getBoolean("alert_visible",true) && (!screenNewsShowing||getPreferences(0).getBoolean("alert_in_news",true));
    alertTile.setVisibility(show&&!inManual()&&!silenceActive&&!siteOpen&&!birthdayShowing&&gameOverlay==null?View.VISIBLE:View.GONE);
    if(alertTile.getVisibility()!=View.VISIBLE)stopAlertEditing(false);
    String style=getPreferences(0).getString("alert_style","tile");
    int opacity=getPreferences(0).getInt("alert_opacity",50);
    if(style.equals("none")){alertTile.setBackgroundColor(Color.TRANSPARENT);alertTile.setElevation(0);}
    else{alertTile.setBackground(bg(Color.argb(style.equals("border")?20:Math.round(opacity*2.55f),10,22,28),12));alertTile.setElevation(dp(3));}
    if(screenNewsShowing)handler.post(()->updateNewsTextFlow());
    // WebView відображає сайт із власним фоном: прозорість підкладки не робить сайт прозорим.
    handler.removeCallbacks(alertRefresh);
    if(alertInterval()>0&&show&&!silenceActive&&!siteOpen&&!birthdayShowing&&gameOverlay==null)handler.postDelayed(alertRefresh,Math.max(10,alertInterval())*1000L);
  }
  private void alertSettings(){
    android.content.SharedPreferences prefs=getPreferences(0);
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(22),dp(12),dp(22),dp(12));
    Switch visible=new Switch(glassContext());visible.setText("Показувати карту");visible.setChecked(prefs.getBoolean("alert_visible",true));box.addView(visible);
    Switch inNews=new Switch(glassContext());inNews.setText("Відображати у новині");inNews.setChecked(prefs.getBoolean("alert_in_news",true));box.addView(inNews);
    Button editBounds=new Button(glassContext());editBounds.setText("Змінити розмір і розміщення (1 хв)");box.addView(editBounds);
    editBounds.setEnabled(visible.isChecked());
    visible.setOnCheckedChangeListener((button,checked)->editBounds.setEnabled(checked));
    TextView sourceTitle=new TextView(this);sourceTitle.setText("Джерело карти");sourceTitle.setTextSize(16);
    sourceTitle.setPadding(0,dp(14),0,0);box.addView(sourceTitle);
    final int[] sourceSelection={alertSource()};
    RadioGroup sources=new RadioGroup(glassContext());sources.setOrientation(RadioGroup.VERTICAL);
    final int[] sourceIds=new int[ALERT_SOURCE_NAMES.length];
    for(int i=0;i<ALERT_SOURCE_NAMES.length;i++){
      RadioButton choice=new RadioButton(glassContext());sourceIds[i]=View.generateViewId();choice.setId(sourceIds[i]);
      choice.setText(ALERT_SOURCE_NAMES[i]);sources.addView(choice);
    }
    sources.check(sourceIds[sourceSelection[0]]);box.addView(sources);
    TextView sourceHint=label("Кожне джерело має власне оформлення. Якщо карта перекрита повідомленням або погано працює у віджеті, виберіть іншу.",12,false);
    sourceHint.setTextColor(Color.DKGRAY);box.addView(sourceHint);
    LinearLayout zoomBox=new LinearLayout(this);zoomBox.setOrientation(LinearLayout.VERTICAL);zoomBox.setPadding(0,dp(10),0,dp(8));
    TextView zoomTitle=new TextView(this);zoomTitle.setText("Початковий масштаб карти DIMAP");zoomTitle.setTextSize(16);zoomBox.addView(zoomTitle);
    final int[] zoomSelection={dimapZoom()};
    RadioGroup zooms=new RadioGroup(glassContext());zooms.setOrientation(RadioGroup.VERTICAL);
    String[] zoomNames={"Уся Україна","Житомирська область","Малин та околиці"};
    final int[] zoomIds=new int[zoomNames.length];
    for(int i=0;i<zoomNames.length;i++){
      RadioButton choice=new RadioButton(glassContext());zoomIds[i]=View.generateViewId();choice.setId(zoomIds[i]);
      choice.setText(zoomNames[i]);zooms.addView(choice);
    }
    zooms.check(zoomIds[zoomSelection[0]]);zoomBox.addView(zooms);
    zooms.setOnCheckedChangeListener((group,id)->{for(int i=0;i<zoomIds.length;i++)if(id==zoomIds[i]){zoomSelection[0]=i;break;}});
    box.addView(zoomBox);
    zoomBox.setVisibility(sourceSelection[0]==2?View.VISIBLE:View.GONE);
    sources.setOnCheckedChangeListener((group,id)->{
      for(int i=0;i<sourceIds.length;i++)if(id==sourceIds[i]){sourceSelection[0]=i;break;}
      zoomBox.setVisibility(sourceSelection[0]==2?View.VISIBLE:View.GONE);
    });
    Button refreshNow=new Button(this);refreshNow.setText("Оновити мапу");box.addView(refreshNow);
    refreshNow.setOnClickListener(v->{
      prefs.edit().putInt("alert_source",sourceSelection[0]).putInt("dimap_zoom",zoomSelection[0]).apply();
      if(alertWeb!=null){
        handler.removeCallbacks(alertRefresh);
        loadAlertSource(true);
        if(alertInterval()>0&&alertTile!=null&&alertTile.getVisibility()==View.VISIBLE)handler.postDelayed(alertRefresh,Math.max(10,alertInterval())*1000L);
      }
      Toast.makeText(this,"Оновлення мапи…",Toast.LENGTH_SHORT).show();
    });
    TextView refreshTitle=new TextView(this);refreshTitle.setText("Примусове перезавантаження карти");refreshTitle.setTextSize(16);box.addView(refreshTitle);
    Spinner intervals=new Spinner(glassContext());String[] choices={"Без примусового перезавантаження","10 секунд","15 секунд","30 секунд","1 хвилина","2 хвилини","5 хвилин"};int[] values={0,10,15,30,60,120,300};
    intervals.setAdapter(new ArrayAdapter<String>(glassContext(),android.R.layout.simple_spinner_dropdown_item,choices));
    for(int i=0;i<values.length;i++)if(values[i]==alertInterval())intervals.setSelection(i);box.addView(intervals);
    TextView intervalHint=label("Без перезавантаження карта оновлює дані власними засобами. Перевіряйте стан з’єднання; за потреби натисніть «Оновити мапу».",12,false);
    intervalHint.setTextColor(Color.DKGRAY);box.addView(intervalHint);
    TextView appearance=new TextView(this);appearance.setText("Оформлення карти");appearance.setTextSize(16);appearance.setPadding(0,dp(12),0,0);box.addView(appearance);
    Spinner styles=new Spinner(glassContext());String[] st={"Без рамки та фону","Напівпрозора плитка","Тонка рамка"};String[] keys={"none","tile","border"};
    styles.setAdapter(new ArrayAdapter<String>(glassContext(),android.R.layout.simple_spinner_dropdown_item,st));
    String selected=prefs.getString("alert_style","tile");for(int i=0;i<keys.length;i++)if(keys[i].equals(selected))styles.setSelection(i);box.addView(styles);
    TextView opLabel=new TextView(this);opLabel.setText("Непрозорість плитки: "+prefs.getInt("alert_opacity",50)+"%");box.addView(opLabel);
    SeekBar op=new SeekBar(glassContext());op.setMax(80);op.setProgress(prefs.getInt("alert_opacity",50)-10);box.addView(op);
    op.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){opLabel.setText("Непрозорість плитки: "+(v+10)+"%");}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
    TextView hint=new TextView(this);hint.setText("Редагування розміру та розміщення доступне лише після натискання кнопки в налаштуваннях. Через 1 хв зміни зберігаються автоматично. Сайт може не підтримувати вбудовування в WebView.");box.addView(hint);
    ScrollView scroll=new ScrollView(this);scroll.addView(box);
    Runnable save=()->{prefs.edit().putBoolean("alert_visible",visible.isChecked()).putBoolean("alert_in_news",inNews.isChecked())
        .putInt("alert_source",sourceSelection[0]).putInt("dimap_zoom",zoomSelection[0]).putInt("alert_interval",values[intervals.getSelectedItemPosition()])
        .putString("alert_style",keys[styles.getSelectedItemPosition()]).putInt("alert_opacity",op.getProgress()+10).apply();loadAlertSource();applyAlertAppearance();};
    AlertDialog dialog=new GlassBuilder().setTitle("Налаштування карти").setView(scroll)
      .setPositiveButton("Зберегти",(d,w)->save.run()).setNegativeButton("Скасувати",null).create();
    editBounds.setOnClickListener(v->{
      if(!visible.isChecked())return;
      save.run();dialog.dismiss();
      if(siteOpen)showVideo();
      startAlertEditing();
    });
    showGlass(dialog,false);
  }

  private String appVersion(){
    try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
    catch(Exception e){return "невідома";}
  }
  private int compareVersions(String a,String b){
    String[] x=a.replaceFirst("^[vV]","").split("\\.");
    String[] y=b.replaceFirst("^[vV]","").split("\\.");
    for(int i=0;i<Math.max(x.length,y.length);i++){
      int n=0,m=0;
      try{if(i<x.length)n=Integer.parseInt(x[i].replaceAll("[^0-9].*$",""));}catch(Exception ignored){}
      try{if(i<y.length)m=Integer.parseInt(y[i].replaceAll("[^0-9].*$",""));}catch(Exception ignored){}
      if(n!=m)return Integer.compare(n,m);
    }
    return 0;
  }
  private void updateSettings(){
    new GlassBuilder().setTitle("Оновлення MalinForest")
      .setMessage("Встановлена версія: "+appVersion()+"\n\nОновлення перевіряються у GitHub Releases. Потрібен інтернет.")
      .setPositiveButton("Перевірити оновлення",(d,w)->checkForUpdate())
      .setNegativeButton("Закрити",null).show();
  }
  private void checkForUpdate(){
    final ProgressDialog progress=new ProgressDialog(glassContext());
    progress.setTitle("Оновлення MalinForest");progress.setMessage("Перевіряємо наявність нової версії…");
    progress.setIndeterminate(true);progress.setCancelable(false);showGlass(progress,false);
    new Thread(()->{
      String version=null,url=null,error=null;
      try{
        HttpURLConnection c=(HttpURLConnection)new URL(RELEASE_API).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(12000);
        c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("User-Agent","MalinForest-Android-Updater");
        try{
          if(c.getResponseCode()!=200)throw new IOException("GitHub HTTP "+c.getResponseCode());
          ByteArrayOutputStream bytes=new ByteArrayOutputStream();
          try(InputStream in=c.getInputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){bytes.write(buf,0,n);if(bytes.size()>512*1024)throw new IOException("Завелика відповідь сервера");}
          }
          JSONObject release=new JSONObject(bytes.toString("UTF-8"));
          version=release.optString("tag_name","").replaceFirst("^[vV]","");
          if(!version.matches("[0-9]+(\\.[0-9]+)*"))throw new IOException("Некоректна версія релізу");
          JSONArray assets=release.optJSONArray("assets");
          if(assets!=null)for(int i=0;i<assets.length();i++){
            JSONObject asset=assets.getJSONObject(i);
            String name=asset.optString("name","");
            if(name.equals("MalinForest-"+version+".apk")||name.equals("MalinForest-"+version+".apk")){
              url=asset.optString("browser_download_url","");break;
            }
          }
          if(url!=null&&!url.startsWith("https://github.com/1796caesar-cmd/MalinForest/releases/download/"))url=null;
        }finally{c.disconnect();}
      }catch(Exception e){error=e.getMessage();}
      final String latest=version,apkUrl=url,problem=error;
      runOnUiThread(()->{
        if(isFinishing())return;
        progress.dismiss();
        if(problem!=null){new GlassBuilder().setTitle("Помилка перевірки")
          .setMessage("Не вдалося перевірити оновлення.\n"+problem).setPositiveButton("OK",null).show();return;}
        if(compareVersions(latest,appVersion())<=0){new GlassBuilder()
          .setTitle("Оновлень немає").setMessage("Встановлено останню версію: "+appVersion())
          .setPositiveButton("OK",null).show();return;}
        if(apkUrl==null){new GlassBuilder().setTitle("Доступна версія "+latest)
          .setMessage("У GitHub Releases поки немає APK для цієї версії.")
          .setPositiveButton("OK",null).show();return;}
        new GlassBuilder().setTitle("Доступна нова версія "+latest)
          .setMessage("Встановлена: "+appVersion()+"\nНова: "+latest+"\n\nЗавантажити APK та запустити встановлення?")
          .setPositiveButton("Завантажити та встановити",(d,w)->downloadUpdate(apkUrl,latest))
          .setNegativeButton("Пізніше",null).show();
      });
    }).start();
  }
  private String updateMegabytes(long bytes){
    return String.format(new Locale("uk","UA"),"%.1f",bytes/1048576.0);
  }
  private void dismissUpdateProgress(){
    handler.removeCallbacks(updateProgressPoll);
    if(updateProgressDialog!=null){updateProgressDialog.dismiss();updateProgressDialog=null;}
    updateProgressBar=null;updateProgressPercent=null;updateProgressBytes=null;updateProgressStatus=null;
  }
  private void unregisterUpdateReceiver(){
    if(updateReceiver!=null){try{unregisterReceiver(updateReceiver);}catch(Exception ignored){}updateReceiver=null;}
  }
  private void cancelUpdateDownload(){
    handler.removeCallbacks(updateProgressPoll);
    if(updateManager!=null&&updateDownloadId!=-1)updateManager.remove(updateDownloadId);
    updateDownloadId=-1;
    unregisterUpdateReceiver();
    dismissUpdateProgress();
  }
  private void refreshUpdateProgress(){
    if(updateManager==null||updateDownloadId==-1||updateProgressDialog==null)return;
    try(Cursor cursor=updateManager.query(new android.app.DownloadManager.Query().setFilterById(updateDownloadId))){
      if(cursor==null||!cursor.moveToFirst()){
        finishUpdateDownload(false,null);return;
      }
      int status=cursor.getInt(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS));
      long downloaded=cursor.getLong(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
      long total=cursor.getLong(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
      if(updateProgressBytes!=null)updateProgressBytes.setText(total>0
        ?updateMegabytes(downloaded)+" / "+updateMegabytes(total)+" МБ"
        :updateMegabytes(downloaded)+" МБ завантажено");
      if(total>0){
        int percent=(int)Math.min(100,Math.max(0,downloaded*100L/total));
        if(updateProgressBar!=null){updateProgressBar.setIndeterminate(false);updateProgressBar.setProgress(percent);}
        if(updateProgressPercent!=null)updateProgressPercent.setText(percent+"%");
      }else{
        if(updateProgressBar!=null)updateProgressBar.setIndeterminate(true);
        if(updateProgressPercent!=null)updateProgressPercent.setText("Завантаження…");
      }
      if(status==android.app.DownloadManager.STATUS_SUCCESSFUL){
        finishUpdateDownload(true,updateManager.getUriForDownloadedFile(updateDownloadId));return;
      }
      if(status==android.app.DownloadManager.STATUS_FAILED){finishUpdateDownload(false,null);return;}
      if(updateProgressStatus!=null)updateProgressStatus.setText(status==android.app.DownloadManager.STATUS_PAUSED
        ?"Очікування мережі…":"Завантаження файлу APK…");
    }catch(Exception e){finishUpdateDownload(false,null);return;}
    handler.postDelayed(updateProgressPoll,500);
  }
  private void finishUpdateDownload(boolean success,Uri apk){
    handler.removeCallbacks(updateProgressPoll);
    unregisterUpdateReceiver();
    updateDownloadId=-1;
    if(updateProgressDialog==null)return;
    if(!success||apk==null){
      dismissUpdateProgress();
      if(!isFinishing())new GlassBuilder().setTitle("Помилка завантаження")
        .setMessage("Не вдалося завантажити APK. Перевірте інтернет і повторіть спробу.")
        .setPositiveButton("OK",null).show();
      return;
    }
    downloadedUpdateUri=apk;
    if(updateProgressBar!=null){updateProgressBar.setIndeterminate(false);updateProgressBar.setProgress(100);}
    if(updateProgressPercent!=null)updateProgressPercent.setText("100%");
    if(updateProgressStatus!=null)updateProgressStatus.setText("Завантаження завершено. Можна встановлювати.");
    updateProgressDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText("Закрити");
    android.widget.Button install=updateProgressDialog.getButton(AlertDialog.BUTTON_POSITIVE);
    install.setVisibility(View.VISIBLE);
    install.setEnabled(true);
  }
  private void downloadUpdate(String url,String version){
    try{
      if(updateDownloadId!=-1)cancelUpdateDownload();
      updateManager=(android.app.DownloadManager)getSystemService(DOWNLOAD_SERVICE);
      android.app.DownloadManager.Request request=new android.app.DownloadManager.Request(Uri.parse(url));
      request.setTitle("MalinForest v"+version);
      request.setDescription("Оновлення MalinForest");
      request.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
      request.setMimeType("application/vnd.android.package-archive");
      request.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,"MalinForest-"+version+".apk");
      updateDownloadId=updateManager.enqueue(request);
      downloadedUpdateUri=null;
      LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
      int pad=(int)(20*getResources().getDisplayMetrics().density);
      layout.setPadding(pad,pad,pad,pad);
      updateProgressPercent=new TextView(this);updateProgressPercent.setText("0%");
      updateProgressPercent.setTextSize(26);updateProgressPercent.setTypeface(null,Typeface.BOLD);
      layout.addView(updateProgressPercent);
      updateProgressBytes=new TextView(this);updateProgressBytes.setText("0.0 МБ завантажено");
      layout.addView(updateProgressBytes);
      updateProgressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
      updateProgressBar.setMax(100);updateProgressBar.setProgress(0);
      LinearLayout.LayoutParams barParams=new LinearLayout.LayoutParams(-1,(int)(12*getResources().getDisplayMetrics().density));
      barParams.topMargin=pad;barParams.bottomMargin=pad;
      layout.addView(updateProgressBar,barParams);
      updateProgressStatus=new TextView(this);updateProgressStatus.setText("Завантаження файлу APK…");
      layout.addView(updateProgressStatus);
      updateProgressDialog=new GlassBuilder().setTitle("Оновлення MalinForest v"+version)
        .setView(layout).setNegativeButton("Скасувати",null)
        .setPositiveButton("Встановити",(d,w)->{Uri apk=downloadedUpdateUri;dismissUpdateProgress();if(apk!=null)installUpdate(apk);})
        .setCancelable(false).create();
      updateProgressDialog.setOnShowListener(d->{
        updateProgressDialog.getButton(AlertDialog.BUTTON_POSITIVE).setVisibility(View.GONE);
        updateProgressDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
          if(updateDownloadId!=-1)cancelUpdateDownload();else dismissUpdateProgress();
        });
      });
      showGlass(updateProgressDialog,false);
      updateReceiver=new BroadcastReceiver(){@Override public void onReceive(Context context,Intent intent){
        if(intent.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID,-1)==updateDownloadId)
          handler.post(updateProgressPoll);
      }};
      registerReceiver(updateReceiver,new IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE));
      handler.post(updateProgressPoll);
    }catch(Exception e){
      cancelUpdateDownload();
      new GlassBuilder().setTitle("Помилка завантаження")
        .setMessage(e.getMessage()).setPositiveButton("OK",null).show();
    }
  }
  private void installUpdate(Uri apk){
    try{
      Intent install=new Intent(Intent.ACTION_VIEW);
      install.setDataAndType(apk,"application/vnd.android.package-archive");
      install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(install);
    }catch(Exception e){new GlassBuilder().setTitle("Встановлення оновлення")
      .setMessage("Не вдалося відкрити встановлення APK. Перевірте дозвіл на встановлення з цього джерела.\n"+e.getMessage())
      .setPositiveButton("OK",null).show();}
  }

  // PIN protects access to the menu, not the normal information panel or games.
  private static final String MENU_PIN_PREF="menu_pin_verifier_v1";
  private AlertDialog pinDialog;
  private int pinFailedAttempts=0;
  private long pinRetryAfter=0;

  // Keep only a random salt and a derived verifier in private preferences.
  // PBKDF2WithHmacSHA1 is supported on every Android version targeted by this app.
  private static final class MenuPin {
    static boolean valid(String pin){return pin!=null&&pin.matches("[0-9]{4}");}
    static byte[] derive(String pin,byte[] salt) throws java.security.GeneralSecurityException {
      javax.crypto.spec.PBEKeySpec spec=new javax.crypto.spec.PBEKeySpec(pin.toCharArray(),salt,60000,256);
      try{return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();}
      finally{spec.clearPassword();}
    }
    static String hex(byte[] bytes){
      char[] digits="0123456789abcdef".toCharArray(), out=new char[bytes.length*2];
      for(int i=0;i<bytes.length;i++){out[i*2]=digits[(bytes[i]>>4)&15];out[i*2+1]=digits[bytes[i]&15];}
      return new String(out);
    }
    static byte[] unhex(String text){
      if(text.length()%2!=0)throw new IllegalArgumentException("Invalid hex");
      byte[] bytes=new byte[text.length()/2];
      for(int i=0;i<bytes.length;i++){
        int hi=Character.digit(text.charAt(i*2),16),lo=Character.digit(text.charAt(i*2+1),16);
        if(hi<0||lo<0)throw new IllegalArgumentException("Invalid hex");
        bytes[i]=(byte)((hi<<4)|lo);
      }
      return bytes;
    }
    static String create(String pin) throws java.security.GeneralSecurityException {
      if(!valid(pin))throw new IllegalArgumentException("Invalid PIN");
      byte[] salt=new byte[16];new java.security.SecureRandom().nextBytes(salt);
      return hex(salt)+":"+hex(derive(pin,salt));
    }
    static boolean matches(String pin,String stored){
      if(!valid(pin)||stored==null||!stored.matches("[0-9a-f]{32}:[0-9a-f]{64}"))return false;
      try{
        String[] parts=stored.split(":");
        return java.security.MessageDigest.isEqual(unhex(parts[1]),derive(pin,unhex(parts[0])));
      }catch(Exception e){return false;}
    }
  }
  private boolean menuPinEnabled(){return getPreferences(0).contains(MENU_PIN_PREF);}
  private void resetPinAttempts(){pinFailedAttempts=0;pinRetryAfter=0;}
  private String verifyMenuPin(String pin){
    long left=pinRetryAfter-SystemClock.elapsedRealtime();
    if(left>0)return "Забагато спроб. Зачекайте "+((left+999)/1000)+" с.";
    if(MenuPin.matches(pin,getPreferences(0).getString(MENU_PIN_PREF,null))){resetPinAttempts();return null;}
    if(++pinFailedAttempts>=5){
      pinFailedAttempts=0;pinRetryAfter=SystemClock.elapsedRealtime()+30000L;
      return "Неправильний PIN-код. Повторіть через 30 с.";
    }
    return "Неправильний PIN-код. Спробуйте ще раз.";
  }
  private interface PinCheck {String check(String pin);}
  private interface PinAccepted {void accept(String pin);}

  // Large panels use a discreet, narrow keypad; phones keep comfortable touch targets.
  private boolean compactPinDisplay(){
    android.content.res.Configuration c=getResources().getConfiguration();
    boolean television=(c.uiMode&android.content.res.Configuration.UI_MODE_TYPE_MASK)
      ==android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
    return television||c.smallestScreenWidthDp>=600||(c.screenWidthDp>=1000&&c.screenHeightDp>=500);
  }
  private void sizePinWindow(AlertDialog dialog){
    if(dialog==null||dialog.getWindow()==null)return;
    int width=getResources().getDisplayMetrics().widthPixels;
    int available=Math.max(dp(160),width-dp(24));
    int wanted=compactPinDisplay()?Math.min(dp(260),Math.max(dp(225),Math.round(width*0.20f))):Math.min(dp(440),available);
    dialog.getWindow().setLayout(Math.min(available,wanted),WindowManager.LayoutParams.WRAP_CONTENT);
  }
  @Override public void onConfigurationChanged(android.content.res.Configuration config){
    super.onConfigurationChanged(config);
    if(pinDialog!=null&&pinDialog.isShowing())sizePinWindow(pinDialog);
    if(alertEditing)stopAlertEditing(false);
  }
  // A touch keypad works even if the kiosk has no configured Android keyboard.
  private void showPinPad(String title,String message,PinCheck check,PinAccepted accepted,Runnable cancelled){
    if(isFinishing()||isDestroyed()||(pinDialog!=null&&pinDialog.isShowing()))return;
    boolean compact=compactPinDisplay();
    LinearLayout column=new LinearLayout(glassContext());column.setOrientation(LinearLayout.VERTICAL);
    column.setPadding(dp(compact?8:16),dp(compact?2:8),dp(compact?8:16),dp(compact?3:8));
    ScrollView scroll=new ScrollView(glassContext());scroll.addView(column);
    TextView hint=label(message,compact?11:15,false);hint.setTextColor(GLASS_MUTED);hint.setGravity(Gravity.CENTER);
    column.addView(hint,new LinearLayout.LayoutParams(-1,-2));
    TextView dots=label("",compact?19:30,true);dots.setGravity(Gravity.CENTER);dots.setPadding(0,dp(compact?3:8),0,dp(compact?3:8));
    column.addView(dots,new LinearLayout.LayoutParams(-1,dp(compact?34:58)));
    TextView status=label("",compact?11:14,false);status.setGravity(Gravity.CENTER);
    status.setTextColor(0xFFFFA49B);status.setMinHeight(dp(compact?18:36));column.addView(status,new LinearLayout.LayoutParams(-1,-2));
    StringBuilder typed=new StringBuilder(4);
    AlertDialog.Builder builder=new GlassBuilder().setView(scroll)
      .setNegativeButton("Скасувати",null).setPositiveButton("Підтвердити",null);
    if(compact){
      TextView heading=label(title,15,true);heading.setGravity(Gravity.CENTER);heading.setPadding(dp(8),dp(9),dp(8),dp(5));
      builder.setCustomTitle(heading);
    }else builder.setTitle(title);
    AlertDialog dialog=builder.create();
    pinDialog=dialog;
    Runnable refresh=()->{
      StringBuilder masked=new StringBuilder();
      for(int i=0;i<4;i++){if(i>0)masked.append("  ");masked.append(i<typed.length()?"●":"○");}
      dots.setText(masked.toString());dots.setContentDescription("Введено "+typed.length()+" з 4 цифр");
      Button confirm=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
      if(confirm!=null)confirm.setEnabled(typed.length()==4);
    };
    String[][] keypad={{"1","2","3"},{"4","5","6"},{"7","8","9"},{"Очистити","0","⌫"}};
    for(String[] rowKeys:keypad){
      LinearLayout row=new LinearLayout(glassContext());row.setGravity(Gravity.CENTER);
      column.addView(row,new LinearLayout.LayoutParams(-1,-2));
      for(String key:rowKeys){
        TextView button=label(key,key.equals("Очистити")?(compact?9:13):(compact?17:25),true);button.setGravity(Gravity.CENTER);
        button.setBackground(glassTile());button.setFocusable(true);
        if(key.equals("⌫"))button.setContentDescription("Видалити останню цифру");
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(compact?33:48),1);lp.setMargins(dp(compact?2:4),dp(compact?2:3),dp(compact?2:4),dp(compact?2:3));row.addView(button,lp);
        button.setOnClickListener(v->{
          if(key.equals("Очистити"))typed.setLength(0);
          else if(key.equals("⌫")){if(typed.length()>0)typed.deleteCharAt(typed.length()-1);}
          else if(typed.length()<4)typed.append(key);
          status.setText("");refresh.run();
        });
      }
    }
    final boolean[] completed={false};
    dialog.setCanceledOnTouchOutside(false);
    dialog.setOnDismissListener(d->{
      typed.setLength(0);
      if(pinDialog==dialog)pinDialog=null;
      if(!completed[0]&&cancelled!=null&&!isFinishing()&&!isDestroyed())cancelled.run();
    });
    showGlass(dialog,false);
    sizePinWindow(dialog);
    if(compact){
      for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE}){
        Button button=dialog.getButton(which);button.setTextSize(11);button.setMinHeight(dp(34));button.setMinimumHeight(dp(34));
        button.setPadding(dp(5),0,dp(5),0);
      }
    }
    // Prevent PIN dialogs from being captured in screenshots or the recent-apps preview.
    dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    status.setTextColor(0xFFFFA49B);
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
      String pin=typed.toString();
      if(!MenuPin.valid(pin))return;
      String error=check.check(pin);
      if(error!=null){typed.setLength(0);status.setText(error);refresh.run();return;}
      completed[0]=true;
      dialog.dismiss();
      // Clear the reference before proceeding even if onDismiss is delivered asynchronously.
      if(pinDialog==dialog)pinDialog=null;
      if(accepted!=null&&!isFinishing()&&!isDestroyed())accepted.accept(pin);
    });
    refresh.run();
  }
  // External entry points go through this gate. Returning from a submenu does not
  // re-prompt, but closing the menu and opening it again always does.
  private void requestSettings(){
    if(inManual()||silenceActive)return;
    stopAlertEditing(false);
    if(!menuPinEnabled()){settings();return;}
    showPinPad("Захищене меню","Введіть PIN-код для входу в налаштування.",this::verifyMenuPin,
      pin->settings(),null);
  }
  private void pinSettings(){
    if(inManual()||silenceActive)return;
    boolean enabled=menuPinEnabled();
    String[] options=enabled?new String[]{"Змінити PIN-код","Зняти PIN-код"}:new String[]{"Встановити PIN-код"};
    new GlassBuilder().setTitle("Захист PIN-кодом")
      .setItems(options,(d,which)->{
        if(!enabled){newMenuPin(false);return;}
        boolean remove=which==1;
        showPinPad(remove?"Зняти PIN-код":"Змінити PIN-код","Введіть поточний PIN-код.",pin->{
          String error=verifyMenuPin(pin);
          if(error!=null)return error;
          if(remove&&!getPreferences(0).edit().remove(MENU_PIN_PREF).commit())return "Не вдалося зберегти зміни. Спробуйте ще раз.";
          return null;
        },pin->{
          if(remove){resetPinAttempts();Toast.makeText(this,"Захист PIN-кодом вимкнено",Toast.LENGTH_SHORT).show();pinSettings();}
          else newMenuPin(true);
        },this::pinSettings);
      }).setNegativeButton("Назад",(d,w)->settings()).show();
  }
  private void newMenuPin(boolean changing){
    showPinPad(changing?"Змінити PIN-код":"Встановити PIN-код","Введіть новий чотиризначний PIN-код.",pin->null,
      first->showPinPad("Підтвердження PIN-коду","Введіть новий PIN-код повторно.",second->{
        if(!first.equals(second))return "PIN-коди не збігаються. Спробуйте ще раз.";
        try{
          String verifier=MenuPin.create(second);
          if(!getPreferences(0).edit().putString(MENU_PIN_PREF,verifier).commit())return "Не вдалося зберегти PIN-код. Спробуйте ще раз.";
          return null;
        }catch(Exception e){return "Не вдалося встановити PIN-код. Спробуйте ще раз.";}
      },second->{
        resetPinAttempts();Toast.makeText(this,changing?"PIN-код змінено":"Захист PIN-кодом увімкнено",Toast.LENGTH_SHORT).show();pinSettings();
      },this::pinSettings),this::pinSettings);
  }

  private void settings(){
    if(inManual()||silenceActive)return;
    String[] names={"Файли","Відображення елементів","Розклад та час","Звуки та відео","Ручний запуск","Оновлення додатка","Захист PIN-кодом"};
    String[] details={"Папки, Excel та джерела даних","Елементи головного екрана","Привітання, таймери та події","Гучність і відтворення","Привітання та новини","Версія "+appVersion(),menuPinEnabled()?"Захист увімкнено":"Захист вимкнено"};
    int[] icons={0,1,2,3,4,5,10};
    final AlertDialog[] holder=new AlertDialog[1];
    Runnable[] actions={this::filesSettings,this::elementsSettings,this::scheduleSettings,this::mediaSettings,this::manualSettings,this::updateSettings,this::pinSettings};
    View menu=glassGrid(names,details,icons,false,index->{holder[0].dismiss();if(!inManual()&&!silenceActive)actions[index].run();});
    holder[0]=new GlassBuilder().setTitle("Налаштування MalinForest").setView(menu).setNegativeButton("Закрити",null).create();
    showGlass(holder[0],true);
  }
  private void manualSettings(){
    if(silenceActive||inManual())return;
    String[] names={"Привітання іменинників","Привітання ювілярів","Хвилина мовчання","Показ новин"};
    String[] details={"Запустити показ","Запустити показ","Запустити показ","Запустити показ"};
    int[] icons={6,7,8,9};
    View menu=glassGrid(names,details,icons,true,index->{
      if(manualDialog!=null){manualDialog.dismiss();manualDialog=null;}
      startManual(index+1);
    });
    manualDialog=new GlassBuilder().setTitle("Ручний запуск").setView(menu)
      .setNegativeButton("Назад",(d,w)->settings()).create();
    final AlertDialog dialog=manualDialog;
    dialog.setOnDismissListener(d->{if(manualDialog==dialog)manualDialog=null;});
    showGlass(dialog,true);
  }
  private Calendar nextBirthdayDate(Person person){
    Calendar today=Calendar.getInstance();
    today.set(Calendar.HOUR_OF_DAY,0);today.set(Calendar.MINUTE,0);today.set(Calendar.SECOND,0);today.set(Calendar.MILLISECOND,0);
    Calendar date=(Calendar)today.clone();
    // Feb 29 is observed only in a leap year, matching the existing automatic date rule.
    for(int year=today.get(Calendar.YEAR);year<=today.get(Calendar.YEAR)+8;year++){
      date.clear();date.setLenient(false);date.set(year,person.month-1,person.day,0,0,0);
      try{if(date.getTimeInMillis()>=today.getTimeInMillis())return date;}catch(IllegalArgumentException ignored){}
    }
    return null;
  }
  private void startManual(int mode){
    checkSilence();
    if(silenceActive||inManual())return;
    if(birthdayShowing||gameOverlay!=null){Toast.makeText(this,"Спочатку завершіть поточний показ",Toast.LENGTH_SHORT).show();return;}
    // Snapshot the available records; manual navigation never advances the automatic queues.
    if(mode==MANUAL_BIRTHDAY||mode==MANUAL_JUBILEE){
      birthdayQueue.clear();birthdayDeferred.clear();
      long closest=Long.MAX_VALUE;
      for(Person person:people){
        Calendar date=nextBirthdayDate(person);if(date==null)continue;
        int age=date.get(Calendar.YEAR)-person.year;
        if(mode==MANUAL_JUBILEE&&(age<25||age%5!=0))continue;
        long when=date.getTimeInMillis();
        if(when<closest){closest=when;birthdayQueue.clear();}
        if(when==closest)birthdayQueue.add(person);
      }
      if(birthdayQueue.isEmpty()){Toast.makeText(this,"Немає відповідних іменинників у файлі Excel",Toast.LENGTH_LONG).show();return;}
      Collections.sort(birthdayQueue,(a,b)->a.name.compareToIgnoreCase(b.name));
      for(Person person:birthdayQueue)birthdayDeferred.add(!todayKey().equals(new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(nextBirthdayDate(person).getTime())));
    }
    manualMode=mode;manualIndex=0;
    if(siteOpen)showVideo();
    if(screenNewsShowing)finishScreenNews();
    if(video!=null&&video.isPlaying())video.pause();
    syncYoutubePlayback();applyAlertAppearance();updateVisibility();
    setTouchPromptVisible(false);
    if(mode==MANUAL_NEWS){manualNews.clear();manualNews.addAll(eligibleScreenNews());if(manualNews.isEmpty())refreshScreenNews();}
    renderManual();resetManualIdle();
  }
  private void resetManualIdle(){handler.removeCallbacks(manualIdle);if(inManual())handler.postDelayed(manualIdle,60000L);}
  private int manualCount(){
    if(manualMode==MANUAL_BIRTHDAY||manualMode==MANUAL_JUBILEE)return birthdayQueue.size();
    if(manualMode==MANUAL_NEWS)return manualNews.size();
    return 0;
  }
  private TextView manualButton(String text,int color){
    TextView b=label(text,16,true);b.setGravity(Gravity.CENTER);b.setMaxLines(2);b.setPadding(dp(5),dp(2),dp(5),dp(2));
    if(Build.VERSION.SDK_INT>=26)b.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);b.setBackground(bg(color,9));return b;
  }
  private void showManualBar(){
    if(manualBar!=null)root.removeView(manualBar);
    manualBar=new FrameLayout(this);manualBar.setBackgroundColor(0xE610261B);
    FrameLayout.LayoutParams bar=new FrameLayout.LayoutParams(-1,dp(64),Gravity.BOTTOM);
    root.addView(manualBar,bar);
    LinearLayout navigation=new LinearLayout(this);navigation.setGravity(Gravity.CENTER_VERTICAL);navigation.setPadding(dp(10),0,0,0);
    LinearLayout barRow=new LinearLayout(this);barRow.setGravity(Gravity.CENTER_VERTICAL);barRow.setPadding(0,0,dp(10),0);
    manualBar.addView(barRow,new FrameLayout.LayoutParams(-1,-1));
    barRow.addView(navigation,new LinearLayout.LayoutParams(0,-1,2));
    if(manualMode==MANUAL_NEWS||manualCount()>1){
      String previous=manualMode==MANUAL_NEWS?"‹ Попередня новина":"‹ Попередній";
      String next=manualMode==MANUAL_NEWS?"Наступна новина ›":"Наступний ›";
      TextView manualPrevious=manualButton(previous,0xFF32654A),manualNext=manualButton(next,0xFF32654A);
      boolean canNavigate=manualCount()>1;
      manualPrevious.setEnabled(canNavigate);manualNext.setEnabled(canNavigate);
      manualPrevious.setAlpha(canNavigate?1f:0.45f);manualNext.setAlpha(canNavigate?1f:0.45f);
      navigation.addView(manualPrevious,new LinearLayout.LayoutParams(0,dp(48),1));
      LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,dp(48),1);np.leftMargin=dp(8);navigation.addView(manualNext,np);
      manualPrevious.setOnClickListener(v->moveManual(-1));manualNext.setOnClickListener(v->moveManual(1));
    }
    TextView finish=manualButton("Завершити ручний режим",0xFF963D37);
    LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,dp(48),1);ep.leftMargin=dp(10);barRow.addView(finish,ep);
    finish.setOnClickListener(v->finishManual(true));manualBar.bringToFront();
  }
  private void moveManual(int delta){
    int count=manualCount();if(!inManual()||count<2)return;
    manualIndex=(manualIndex+delta+count)%count;renderManual();resetManualIdle();
  }
  private void clearManualMessage(){if(manualMessage!=null){root.removeView(manualMessage);manualMessage=null;}}
  private void showManualMessage(String title,String body){
    clearManualMessage();manualMessage=new FrameLayout(this);manualMessage.setBackground(bg(0xFF173E2B,0));manualMessage.setClickable(true);
    FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-1,-1);mp.bottomMargin=dp(64);root.addView(manualMessage,mp);
    LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setGravity(Gravity.CENTER);column.setPadding(dp(40),dp(90),dp(40),dp(20));
    manualMessage.addView(column,new FrameLayout.LayoutParams(-1,-1));
    TextView heading=label(title,24,true);heading.setTextColor(0xFFFFD992);heading.setGravity(Gravity.CENTER);column.addView(heading);
    TextView message=label(body,40,true);message.setGravity(Gravity.CENTER);message.setPadding(0,dp(22),0,0);column.addView(message);
    if(topPanel!=null)topPanel.bringToFront();
  }
  private void renderManual(){
    if(!inManual())return;
    clearManualMessage();
    if(manualMode==MANUAL_BIRTHDAY||manualMode==MANUAL_JUBILEE){
      handler.removeCallbacks(nextBirthdayCard);birthdayQueueIndex=manualIndex;showNextBirthday();
    }else if(manualMode==MANUAL_NEWS){
      if(screenNewsShowing)finishScreenNews();
      if(manualNews.isEmpty())showManualMessage("ЛІСОВІ НОВИНИ","Очікуємо завантаження новин…");
      else renderScreenNews(manualNews.get(manualIndex));
    }else if(manualMode==MANUAL_SILENCE&&!silenceActive)startSilence(todayKey());
    applyAlertAppearance();if(gamesButton!=null)gamesButton.setVisibility(View.GONE);if(bottomPanel!=null)bottomPanel.setVisibility(View.GONE);
    showManualBar();
  }
  private void finishManual(boolean resume){
    if(!inManual())return;
    handler.removeCallbacks(manualIdle);handler.removeCallbacks(nextBirthdayCard);
    if(manualBar!=null){root.removeView(manualBar);manualBar=null;}
    clearManualMessage();
    if(manualMode==MANUAL_SILENCE&&silenceActive)endSilence();
    if(screenNewsShowing)finishScreenNews();
    if(birthdayShowing){if(birthdayOverlay!=null){root.removeView(birthdayOverlay);birthdayOverlay=null;}stopBirthdayMusic();birthdayShowing=false;}
    manualNews.clear();manualMode=MANUAL_NONE;
    setTouchPromptVisible(true);
    if(resume){updateVisibility();applyAlertAppearance();updateSeasonVisibility();if(activityResumed)playCurrent();}
    else{if(video!=null&&video.isPlaying())video.pause();}
  }
  private void filesSettings(){
    String[] opts={"Вибрати папку з відео","Вибрати папку з файлами (MalinForest)",
      "Оновити список відео","Оновити свята та новини","Перечитати Excel"};
    new GlassBuilder().setTitle("Файли").setItems(opts,(d,w)->{
      if(w==0)chooseFolder();
      if(w==1)chooseDataFolder();
      if(w==2&&folder!=null)loadFolder(folder,true);
      if(w==3){loadHolidays();loadNews();}
      if(w==4){loadData();reloadYoutubeExcel(false);}
    }).setNegativeButton("Назад",(d,w)->settings()).show();
  }
  private void elementsSettings(){
    String[] names={"Ігри","Налаштування карти","Іменинники",
      "Фото на ДН","Фото на ювілей","Свята","Онлайн-новини","Факти з Excel","Сезонні ефекти","Новини між відео","Швидкість стрічки","Новорічні відео з YouTube"};
    String[] keys={null,null,"birthdays","birthday_photos","jubilee_photos","holidays","news","facts",null,null,null,null};
    String[] opts=new String[names.length];
    for(int i=0;i<names.length;i++){
      if(i==0){opts[i]=names[i]+(enabled("games")?" ("+enabledGameCount()+" з "+GAME_NAMES.length+")":" (вимкнено)")+"  ›";continue;}
      if(i==11){opts[i]=(youtubeEnabled()?"☑  ":"☐  ")+names[i]+"  ›";continue;}
      if(keys[i]==null){opts[i]=names[i]+"  ›";continue;}
      opts[i]=(enabled(keys[i])?"☑  ":"☐  ")+names[i];
    }
    new GlassBuilder().setTitle("Відображення елементів")
      .setItems(opts,(d,w)->{
        if(w==0){gamesSettings();return;}
        if(w==1){alertSettings();return;}
        if(w==8){seasonSettings();return;}
        if(w==9){screenNewsSettings();return;}
        if(w==10){tickerSpeedSettings();return;}
        if(w==11){youtubeSettings();return;}
        getPreferences(0).edit().putBoolean(keys[w],!enabled(keys[w])).apply();
        updateVisibility();elementsSettings();
      }).setNegativeButton("Назад",(d,w)->settings()).show();
  }



  private void gamesSettings(){
    String[] labels=new String[GAME_NAMES.length+1];
    labels[0]=(enabled("games")?"☑  ":"☐  ")+"Кнопка інтерактивних ігор";
    for(int i=0;i<GAME_NAMES.length;i++)labels[i+1]=(gameEnabled(i)?"☑  ":"☐  ")+GAME_NAMES[i];
    new GlassBuilder().setTitle("Ігри").setItems(labels,(d,w)->{
      String key=w==0?"games":GAME_KEYS[w-1];
      getPreferences(0).edit().putBoolean(key,!enabled(key)).apply();
      updateVisibility();gamesSettings();
    }).setNegativeButton("Назад",(d,w)->elementsSettings()).show();
  }

  // Independent YouTube mode; the user's local folders and news settings are preserved.
  private boolean youtubeMode(){return youtubeActive;}
  private boolean youtubeEnabled(){return getPreferences(0).getBoolean("new_year_youtube_enabled",false);}
  private boolean youtubeDateLimited(){return getPreferences(0).getBoolean("new_year_youtube_date_limited",false);}
  private String youtubeStartDate(){return getPreferences(0).getString("new_year_youtube_start_date","");}
  private String youtubeEndDate(){return getPreferences(0).getString("new_year_youtube_end_date","");}
  private static boolean validYoutubeRange(String start,String end){
    return start.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")&&end.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")&&start.compareTo(end)<=0;
  }
  private static boolean youtubeWithinDates(String today,String start,String end){
    return validYoutubeRange(start,end)&&today.compareTo(start)>=0&&today.compareTo(end)<=0;
  }
  private boolean desiredYoutubeMode(){
    if(!youtubeEnabled()||excelYoutubeIds.isEmpty())return false;
    if(!youtubeDateLimited())return true;
    return youtubeWithinDates(todayKey(),youtubeStartDate(),youtubeEndDate());
  }
  // Reconcile on startup, resume, settings changes and every clock tick.
  // Keep the user's enable preference armed outside the selected dates.
  private boolean refreshYoutubeMode(boolean reload){
    boolean wanted=desiredYoutubeMode();
    if(wanted==youtubeActive&&!(reload&&wanted))return false;
    youtubeActive=wanted;
    applyYoutubeMode();
    return true;
  }
  private String displayYoutubeDate(String value){
    if(!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))return "не вибрано";
    return value.substring(8,10)+"."+value.substring(5,7)+"."+value.substring(0,4);
  }
  private String youtubeScheduleStatus(){
    if(!youtubeEnabled())return "вимкнено";
    if(!youtubeDateLimited())return youtubeIds().isEmpty()?"очікує посилань з Excel":"до ручного вимкнення";
    if(!validYoutubeRange(youtubeStartDate(),youtubeEndDate()))return "виберіть дати";
    String today=todayKey();
    if(today.compareTo(youtubeStartDate())<0)return "очікує початку";
    if(today.compareTo(youtubeEndDate())>0)return "період завершено";
    return youtubeIds().isEmpty()?"очікує посилань з Excel":"відтворення за розкладом";
  }
  private interface YoutubeDateSelected {void accept(String date);}
  private void chooseYoutubeDate(String title,String value,YoutubeDateSelected onSelected){
    Calendar c=Calendar.getInstance();
    if(value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")){
      c.set(Integer.parseInt(value.substring(0,4)),Integer.parseInt(value.substring(5,7))-1,Integer.parseInt(value.substring(8,10)));
    }
    DatePickerDialog picker=new DatePickerDialog(glassContext(),(view,y,m,d)->onSelected.accept(String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d)),c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH));
    picker.setTitle(title);showGlassPicker(picker);
  }
  private void youtubeDateSettings(boolean enableOnSave){
    String start=youtubeStartDate(),end=youtubeEndDate();
    if(!validYoutubeRange(start,end)){start=todayKey();end=start;}
    final String[] dates={start,end};
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(8),dp(20),dp(8));
    TextView hint=label("Показ з 00:00 першого дня до кінця останнього дня включно.",14,false);
    box.addView(hint,new LinearLayout.LayoutParams(-1,-2));
    Button from=new Button(glassContext()),to=new Button(glassContext());
    from.setText("З: "+displayYoutubeDate(dates[0]));to.setText("По: "+displayYoutubeDate(dates[1]));
    box.addView(from,new LinearLayout.LayoutParams(-1,-2));box.addView(to,new LinearLayout.LayoutParams(-1,-2));
    from.setOnClickListener(v->chooseYoutubeDate("Початок показу",dates[0],date->{dates[0]=date;from.setText("З: "+displayYoutubeDate(date));}));
    to.setOnClickListener(v->chooseYoutubeDate("Останній день показу",dates[1],date->{dates[1]=date;to.setText("По: "+displayYoutubeDate(date));}));
    AlertDialog dialog=new GlassBuilder().setTitle("Період новорічного показу").setView(box)
      .setNegativeButton("Назад",(d,w)->youtubeSettings()).setPositiveButton("Зберегти",null).create();
    dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
      if(!validYoutubeRange(dates[0],dates[1])){Toast.makeText(this,"Дата завершення не може бути раніше дати початку",Toast.LENGTH_LONG).show();return;}
      SharedPreferences.Editor editor=getPreferences(0).edit().putString("new_year_youtube_start_date",dates[0]).putString("new_year_youtube_end_date",dates[1]);
      if(enableOnSave)editor.putBoolean("new_year_youtube_date_limited",true);
      editor.apply();refreshYoutubeMode(false);dialog.dismiss();youtubeSettings();
    }));showGlass(dialog,false);
  }
  private static final String YOUTUBE_EXCEL="Новорічні відео.xlsx";
  private ArrayList<String> excelYoutubeIds=new ArrayList<>();
  private String youtubeExcelStatus="ще не прочитано";
  private int youtubeExcelRequest=0;
  private ArrayList<String> youtubeIds(){return new ArrayList<>(excelYoutubeIds);}
  private void reloadYoutubeExcel(boolean manual){
    final int request=++youtubeExcelRequest;
    final Uri source=dataFolder;
    if(source==null){
      boolean changed=!excelYoutubeIds.isEmpty();excelYoutubeIds.clear();youtubeExcelStatus="папку MalinForest не вибрано";
      if(changed)refreshYoutubeMode(false);
      if(manual){Toast.makeText(this,youtubeExcelStatus,Toast.LENGTH_LONG).show();youtubeSettings();}return;
    }
    new Thread(()->{
      ArrayList<String> ids=new ArrayList<>();String status;
      try{
        Uri f=dataFile(YOUTUBE_EXCEL);
        if(f==null)status="файл не знайдено";
        else{
          LinkedHashMap<String,ArrayList<String[]>> wb=readWorkbook(f);
          int invalid=0;
          if(!wb.isEmpty())for(String[] row:wb.values().iterator().next()){
            String link=row[0].trim();if(link.isEmpty()||link.equalsIgnoreCase("Посилання на YouTube"))continue;
            String id=youtubeId(link);if(id==null)invalid++;else if(!ids.contains(id))ids.add(id);
          }
          status="відео: "+ids.size()+(invalid>0?", пропущено некоректних: "+invalid:"");
        }
      }catch(Exception ex){status="помилка читання Excel";ids.clear();}
      final String message=status;
      runOnUiThread(()->{
        if(request!=youtubeExcelRequest||!Objects.equals(source,dataFolder)||isFinishing()||isDestroyed())return;
        boolean changed=!excelYoutubeIds.equals(ids);
        excelYoutubeIds=ids;youtubeExcelStatus=message;
        refreshYoutubeMode(changed);
        if(manual){Toast.makeText(this,YOUTUBE_EXCEL+": "+message,Toast.LENGTH_LONG).show();youtubeSettings();}
      });
    }).start();
  }
  private String youtubeId(String raw){
    try{
      String value=raw.trim();if(!value.contains("://"))value="https://"+value;
      Uri uri=Uri.parse(value);String host=uri.getHost();String scheme=uri.getScheme();
      if(host==null||(!"https".equalsIgnoreCase(scheme)&&!"http".equalsIgnoreCase(scheme)))return null;
      host=host.toLowerCase(Locale.ROOT);List<String> parts=uri.getPathSegments();String id=null;
      if(host.equals("youtu.be")){if(parts.size()==1)id=parts.get(0);}
      else if(host.equals("youtube.com")||host.equals("www.youtube.com")||host.equals("m.youtube.com")||host.equals("music.youtube.com")){
        if(parts.size()==1&&parts.get(0).equals("watch"))id=uri.getQueryParameter("v");
        else if(parts.size()==2&&Arrays.asList("shorts","embed","live").contains(parts.get(0)))id=parts.get(1);
      }
      return id!=null&&id.matches("[A-Za-z0-9_-]{11}")?id:null;
    }catch(Exception ignored){return null;}
  }
  private void youtubeSettings(){
    ArrayList<String> items=new ArrayList<>();
    items.add((youtubeEnabled()?"☑  ":"☐  ")+"Новорічний режим — "+youtubeScheduleStatus());
    items.add((youtubeDateLimited()?"☑  ":"☐  ")+"Показувати за датами");
    items.add("Період: "+displayYoutubeDate(youtubeStartDate())+" — "+displayYoutubeDate(youtubeEndDate())+"  ›");
    items.add("Перечитати Excel — "+youtubeExcelStatus);
    items.add((youtubeAudioOnly()?"☑  ":"☐  ")+"Лише звук (без відео)");
    items.add((youtubeFullscreen()?"☑  ":"☐  ")+"На весь екран"+(youtubeAudioOnly()?" (лише звук має пріоритет)":""));
    new GlassBuilder().setTitle("Новорічні відео з YouTube")
      .setItems(items.toArray(new String[0]),(d,w)->{
        if(w==0){
          getPreferences(0).edit().putBoolean("new_year_youtube_enabled",!youtubeEnabled()).apply();refreshYoutubeMode(false);youtubeSettings();}
        else if(w==1){
          if(!youtubeDateLimited()&&!validYoutubeRange(youtubeStartDate(),youtubeEndDate())){youtubeDateSettings(true);return;}
          getPreferences(0).edit().putBoolean("new_year_youtube_date_limited",!youtubeDateLimited()).apply();refreshYoutubeMode(false);youtubeSettings();
        }
        else if(w==2)youtubeDateSettings(false);
        else if(w==3)reloadYoutubeExcel(true);
        else if(w==4){getPreferences(0).edit().putBoolean("new_year_youtube_audio_only",!youtubeAudioOnly()).apply();applyYoutubePresentation();youtubeSettings();}
        else if(w==5){getPreferences(0).edit().putBoolean("new_year_youtube_fullscreen",!youtubeFullscreen()).apply();applyYoutubePresentation();youtubeSettings();}
      }).setNegativeButton("Назад",(d,w)->elementsSettings()).setNeutralButton("Де файл?",(d,w)->{
        new GlassBuilder().setTitle(YOUTUBE_EXCEL).setMessage("Покладіть файл у вибрану папку MalinForest поруч з Іменинники.xlsx. Вставляйте повні посилання на окремі відео у стовпець A першого аркуша, по одному на рядок. Список читається лише під час запуску додатка або після натискання Перечитати Excel у меню.")
          .setPositiveButton("Назад",(a,b)->youtubeSettings()).show();
      }).show();
  }
  private boolean youtubeAudioOnly(){return getPreferences(0).getBoolean("new_year_youtube_audio_only",false);}
  private boolean youtubeFullscreen(){return getPreferences(0).getBoolean("new_year_youtube_fullscreen",false);}
  // Only visible full-screen YouTube replaces the standard background/news cycle.
  // Audio-only takes precedence over the saved full-screen checkbox.
  private boolean youtubeReplacesBackground(){return youtubeMode()&&youtubeFullscreen()&&!youtubeAudioOnly();}
  private boolean youtubeHome(){return activityResumed&&!inManual()&&youtubeMode()&&!siteOpen&&!birthdayShowing&&!silenceActive&&gameOverlay==null;}
  private boolean youtubeBackgroundReplaced=false;
  private void applyYoutubePresentation(){
    boolean replace=youtubeReplacesBackground();
    boolean wasReplaced=youtubeBackgroundReplaced;
    youtubeBackgroundReplaced=replace;
    if(replace){
      if(screenNewsShowing&&!inManual())finishScreenNews();
      if(video!=null)video.pause();
    }
    layoutYoutube();
    updateVisibility();updateSeasonVisibility();
    resumeYoutubeIfHome();
    if(wasReplaced&&!replace&&!siteOpen&&!screenNewsShowing&&!birthdayShowing&&!silenceActive&&gameOverlay==null)playCurrent();
  }
  private boolean localVideoFocusSuppressed=false;
  private void configureLocalVideoAudioFocus(){
    if(video==null||Build.VERSION.SDK_INT<26)return;
    boolean suppress=youtubeMode();
    if(suppress==localVideoFocusSuppressed)return;
    video.setAudioFocusRequest(suppress?AudioManager.AUDIOFOCUS_NONE:AudioManager.AUDIOFOCUS_GAIN);
    if(suppress){
      // Drop any focus held by the previously audible VideoView before starting YouTube.
      AudioManager am=(AudioManager)getSystemService(Context.AUDIO_SERVICE);
      if(am!=null)am.abandonAudioFocus(null);
    }
    localVideoFocusSuppressed=suppress;
  }
  private void applyLocalVideoVolume(){
    if(currentVideoPlayer==null)return;
    float v=youtubeMode()?0f:getPreferences(0).getInt("video_volume",getPreferences(0).getBoolean("sound",false)?100:0)/100f;
    try{currentVideoPlayer.setVolume(v,v);}catch(Exception ignored){}
  }
  private void youtubeCommand(String js){if(youtubeWeb!=null)youtubeWeb.evaluateJavascript(js,null);}
  private void syncYoutubePlayback(){
    if(youtubeWeb==null||youtubeTile==null)return;
    boolean on=youtubeHome();
    if(!on){try{if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MUTE_AUDIO))androidx.webkit.WebViewCompat.setAudioMuted(youtubeWeb,true);}catch(Exception ignored){} }
    youtubeCommand("if(window.setPlaybackActive)window.setPlaybackActive("+on+")");
    youtubeTile.setVisibility(on&&!youtubeAudioOnly()?View.VISIBLE:View.INVISIBLE);
    if(on){try{if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MUTE_AUDIO))androidx.webkit.WebViewCompat.setAudioMuted(youtubeWeb,false);}catch(Exception ignored){} }
  }
  private void resumeYoutubeIfHome(){if(youtubeHome())startYoutube();else syncYoutubePlayback();}
  private void applyYoutubeMode(){
    stopYoutube();configureLocalVideoAudioFocus();applyLocalVideoVolume();
    applyYoutubePresentation();
  }
  private void stopYoutube(){
    WebView old=youtubeWeb;youtubeWeb=null;
    if(old!=null){old.stopLoading();if(youtubeTile!=null)youtubeTile.removeView(old);old.destroy();}
    if(youtubeTile!=null){if(youtubeTile.getParent() instanceof ViewGroup)((ViewGroup)youtubeTile.getParent()).removeView(youtubeTile);youtubeTile=null;}
    youtubeHeader=null;youtubeMoveHandle=null;youtubeResizeHandle=null;youtubeEditing=false;
  }
  private void saveYoutubeBounds(){
    if(youtubeTile==null||youtubeTile.getParent()!=root)return;
    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)youtubeTile.getLayoutParams();
    if(lp.width<=0||lp.height<=0)return;
    float density=getResources().getDisplayMetrics().density;
    getPreferences(0).edit().putInt("youtube_width",Math.round(lp.width/density))
      .putInt("youtube_x",Math.round(lp.leftMargin/density)).putInt("youtube_y",Math.round(lp.topMargin/density)).apply();
  }
  private int youtubeHeight(int width){return Math.round(width*9f/16f)+dp(28);}
  private int clampYoutubeWidth(int width,int maxW,int maxH){
    int max=Math.max(1,Math.min(maxW,Math.round(Math.max(1,maxH-dp(28))*16f/9f)));
    return Math.max(Math.min(dp(220),max),Math.min(width,max));
  }
  private FrameLayout.LayoutParams savedYoutubeBounds(){
    SharedPreferences prefs=getPreferences(0);int w=dp(prefs.getInt("youtube_width",340));
    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(w,youtubeHeight(w),Gravity.TOP|Gravity.LEFT);
    lp.leftMargin=prefs.contains("youtube_x")?dp(prefs.getInt("youtube_x",12)):Math.max(0,root.getWidth()-w-dp(12));
    lp.topMargin=dp(prefs.getInt("youtube_y",105));
    return lp;
  }
  private void layoutYoutube(){
    if(youtubeTile==null||youtubeWeb==null)return;
    // Keep one player and playlist. Only move the view when the presentation mode changes.
    if(youtubeFullscreen()&&!youtubeAudioOnly()){
      if(youtubeTile.getParent()!=videoLayer){
        if(youtubeEditing)saveYoutubeBounds();
        youtubeEditing=false;
        if(youtubeTile.getParent() instanceof ViewGroup)((ViewGroup)youtubeTile.getParent()).removeView(youtubeTile);
        youtubeHeader.setVisibility(View.GONE);youtubeMoveHandle.setVisibility(View.GONE);youtubeResizeHandle.setVisibility(View.GONE);
        youtubeHeader.setText("🎄 Новорічне відео  ·  утримуйте для зміни");
        youtubeWeb.setLayoutParams(new FrameLayout.LayoutParams(-1,-1));
        // Background video -> YouTube -> seasonal effects / touch prompt -> root panels and map.
        int at=videoLayer.indexOfChild(seasonVideoOverlay);
        videoLayer.addView(youtubeTile,at>=0?at:videoLayer.getChildCount(),new FrameLayout.LayoutParams(-1,-1));
      }
      return;
    }
    if(youtubeTile.getParent()!=root){
      if(youtubeTile.getParent() instanceof ViewGroup)((ViewGroup)youtubeTile.getParent()).removeView(youtubeTile);
      youtubeHeader.setVisibility(View.VISIBLE);
      FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-1);vp.topMargin=dp(28);youtubeWeb.setLayoutParams(vp);
      root.addView(youtubeTile,savedYoutubeBounds());
      if(alertTile!=null)alertTile.bringToFront();
    }
    if(root.getWidth()<=0||root.getHeight()<=0)return;
    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)youtubeTile.getLayoutParams();
    int w=clampYoutubeWidth(lp.width,root.getWidth(),root.getHeight());
    int h=youtubeHeight(w);
    int x=Math.max(0,Math.min(lp.leftMargin,root.getWidth()-w));
    int y=Math.max(0,Math.min(lp.topMargin,root.getHeight()-h));
    if(w!=lp.width||h!=lp.height||x!=lp.leftMargin||y!=lp.topMargin){lp.width=w;lp.height=h;lp.leftMargin=x;lp.topMargin=y;youtubeTile.setLayoutParams(lp);}
  }
  private void setupYoutubeTile(WebView player){
    youtubeTile=new FrameLayout(this);youtubeTile.setBackgroundColor(Color.BLACK);youtubeTile.setClipChildren(true);
    // Separate overlay; the header is the edit handle, leaving the official player controls accessible.
    FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-1);vp.topMargin=dp(28);youtubeTile.addView(player,vp);
    TextView header=label("🎄 Новорічне відео  ·  утримуйте для зміни",11,true);header.setGravity(Gravity.CENTER);header.setBackgroundColor(0xDD244936);
    youtubeTile.addView(header,new FrameLayout.LayoutParams(-1,dp(28),Gravity.TOP));
    TextView move=label("✥",24,true);move.setGravity(Gravity.CENTER);move.setBackground(bg(0xDD355A48,8));
    youtubeTile.addView(move,new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.LEFT));move.setVisibility(View.GONE);
    TextView resize=label("↘",24,true);resize.setGravity(Gravity.CENTER);resize.setBackground(bg(0xDD355A48,8));
    youtubeTile.addView(resize,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.BOTTOM|Gravity.RIGHT));resize.setVisibility(View.GONE);
    youtubeHeader=header;youtubeMoveHandle=move;youtubeResizeHandle=resize;
    header.setOnLongClickListener(v->{if(youtubeFullscreen())return false;youtubeEditing=!youtubeEditing;move.setVisibility(youtubeEditing?View.VISIBLE:View.GONE);resize.setVisibility(youtubeEditing?View.VISIBLE:View.GONE);
      header.setText(youtubeEditing?"Утримуйте, щоб завершити":"🎄 Новорічне відео  ·  утримуйте для зміни");saveYoutubeBounds();return true;});
    View.OnTouchListener adjust=new View.OnTouchListener(){float sx,sy;int x,y,w;
      @Override public boolean onTouch(View v,MotionEvent e){if(!youtubeEditing||youtubeTile==null||youtubeFullscreen())return false;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)youtubeTile.getLayoutParams();
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){sx=e.getRawX();sy=e.getRawY();x=lp.leftMargin;y=lp.topMargin;w=lp.width;return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE){int dx=(int)(e.getRawX()-sx),dy=(int)(e.getRawY()-sy);
          if(v==resize){int delta=Math.abs(dx)>=Math.abs(dy*16f/9f)?dx:Math.round(dy*16f/9f);lp.width=clampYoutubeWidth(w+delta,root.getWidth()-x,root.getHeight()-y);lp.height=youtubeHeight(lp.width);}
          else{lp.leftMargin=Math.max(0,Math.min(root.getWidth()-lp.width,x+dx));lp.topMargin=Math.max(0,Math.min(root.getHeight()-lp.height,y+dy));}
          youtubeTile.setLayoutParams(lp);return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)saveYoutubeBounds();return true;
      }};
    move.setOnTouchListener(adjust);resize.setOnTouchListener(adjust);
    youtubeTile.setVisibility(View.INVISIBLE);
    layoutYoutube();
  }
  private void startYoutube(){
    if(!youtubeHome())return;
    if(youtubeWeb!=null){syncYoutubePlayback();return;}
    ArrayList<String> ids=youtubeIds();if(ids.isEmpty())return;
    final WebView player=new WebView(this);youtubeWeb=player;
    player.setBackgroundColor(0xFF101A14);player.getSettings().setJavaScriptEnabled(true);player.getSettings().setDomStorageEnabled(true);
    player.getSettings().setMediaPlaybackRequiresUserGesture(false);player.getSettings().setAllowFileAccess(false);player.getSettings().setAllowContentAccess(false);
    player.setWebChromeClient(new WebChromeClient());
    player.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame();}
      @Override public boolean shouldOverrideUrlLoading(WebView v,String url){
        Uri u=Uri.parse(url);String host=u.getHost();return !"https".equals(u.getScheme())||host==null||!(host.equals("youtube.com")||host.endsWith(".youtube.com"));}
      @Override public void onPageFinished(WebView v,String url){if(v==youtubeWeb)syncYoutubePlayback();}
    });
    setupYoutubeTile(player);
    syncYoutubePlayback();
    try(InputStream in=getAssets().open("new_year_youtube.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
      byte[] bytes=new byte[4096];int count;while((count=in.read(bytes))!=-1)out.write(bytes,0,count);
      String html=out.toString("UTF-8").replace("__VIDEO_IDS__",new JSONArray(ids).toString())
        .replace("__VOLUME__",String.valueOf(getPreferences(0).getInt("new_year_youtube_volume",70)));
      player.loadDataWithBaseURL("https://"+getPackageName()+"/",html,"text/html","UTF-8",null);
    }catch(Exception e){stopYoutube();Toast.makeText(this,"Не вдалося завантажити програвач YouTube",Toast.LENGTH_LONG).show();}
  }

  private void screenNewsSettings(){
    final android.content.SharedPreferences p=getPreferences(0);
    String[] options={
      (p.getBoolean("screen_news_enabled",false)?"☑":"☐")+" Показувати новини між відео",
      "Кількість відео: "+p.getInt("screen_news_interval",3),
      "Час показу: "+p.getInt("screen_news_seconds",60)+" с",
      "Час одного фото: "+p.getInt("screen_news_photo_seconds",10)+" с",
      (p.getBoolean("screen_news_games_button",false)?"☑":"☐")+" Кнопка ігор під час новини",
      "Оновити новини зараз",
      "Період відображення: "+NEWS_PERIOD_LABELS[newsPeriodIndex()],
      "Стан: "+p.getString("screen_news_status","Ще не перевірено")
    };
    new GlassBuilder().setTitle("Новини між відео")
      .setItems(options,(dialog,which)->{
        if(which==0){
          boolean enabled=!p.getBoolean("screen_news_enabled",false);
          p.edit().putBoolean("screen_news_enabled",enabled).apply();
          if(enabled)refreshScreenNews();
          else if(screenNewsShowing)finishScreenNews();
          screenNewsSettings();
        }else if(which==1){
          String[] labels={"1 відео","2 відео","3 відео","5 відео","10 відео"};
          int[] values={1,2,3,5,10};
          new GlassBuilder().setTitle("Показувати новину через")
            .setItems(labels,(d,i)->{p.edit().putInt("screen_news_interval",values[i]).apply();screenNewsSettings();})
            .setNegativeButton("Назад",(d,i)->screenNewsSettings()).show();
        }else if(which==2){
          String[] labels={"30 секунд","1 хвилина","1 хвилина 30 секунд","2 хвилини","3 хвилини"};
          int[] values={30,60,90,120,180};
          new GlassBuilder().setTitle("Тривалість показу новини")
            .setItems(labels,(d,i)->{p.edit().putInt("screen_news_seconds",values[i]).apply();screenNewsSettings();})
            .setNegativeButton("Назад",(d,i)->screenNewsSettings()).show();
        }else if(which==3){
          final int[] durations={5,10,20,30};
          int current=p.getInt("screen_news_photo_seconds",10);
          int position=1;
          for(int i=0;i<durations.length;i++)if(durations[i]==current)position=i;
          LinearLayout layout=new LinearLayout(this);
          layout.setOrientation(LinearLayout.VERTICAL);
          layout.setPadding(dp(24),dp(16),dp(24),dp(8));
          TextView currentValue=new TextView(this);
          currentValue.setTextSize(18);
          currentValue.setGravity(Gravity.CENTER);
          currentValue.setText(durations[position]+" секунд");
          layout.addView(currentValue,new LinearLayout.LayoutParams(-1,dp(40)));
          SeekBar slider=new SeekBar(glassContext());
          slider.setMax(3);slider.setProgress(position);
          layout.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
          TextView ticks=new TextView(this);
          ticks.setText("5                   10                   20                   30");
          ticks.setTextSize(11);ticks.setGravity(Gravity.CENTER);
          layout.addView(ticks);
          slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean user){currentValue.setText(durations[progress]+" секунд");}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
          });
          new GlassBuilder().setTitle("Час показу одного фото")
            .setView(layout)
            .setPositiveButton("Зберегти",(d,w)->{
              p.edit().putInt("screen_news_photo_seconds",durations[slider.getProgress()]).apply();
              if(screenNewsShowing&&activeNewsPhotos.size()>1){
                handler.removeCallbacks(nextNewsPhoto);
                handler.postDelayed(nextNewsPhoto,newsPhotoDurationMs());
              }
              screenNewsSettings();
            }).setNegativeButton("Скасувати",(d,w)->screenNewsSettings()).show();
        }else if(which==4){
          p.edit().putBoolean("screen_news_games_button",!p.getBoolean("screen_news_games_button",false)).apply();
          if(screenNewsShowing&&gamesButton!=null)
            gamesButton.setVisibility(gamesAvailable()&&p.getBoolean("screen_news_games_button",false)?View.VISIBLE:View.GONE);
          screenNewsSettings();
        }else if(which==5){
          refreshScreenNews();loadNews();Toast.makeText(this,"Оновлюємо новини…",Toast.LENGTH_SHORT).show();
          screenNewsSettings();
        }else if(which==6){
          new GlassBuilder().setTitle("Період відображення новин")
            .setSingleChoiceItems(NEWS_PERIOD_LABELS,newsPeriodIndex(),(d,i)->{
              p.edit().putInt("news_period_months",NEWS_PERIODS[i]).apply();
              d.dismiss();applyNewsPeriod();loadNews();
              if(p.getBoolean("screen_news_enabled",false))refreshScreenNews();
              screenNewsSettings();
            }).setNegativeButton("Назад",(d,w)->screenNewsSettings()).show();
        }
      }).setNegativeButton("Назад",(d,w)->elementsSettings()).show();
  }

  private int newsPeriodIndex(){
    int months=getPreferences(0).getInt("news_period_months",3);
    for(int i=0;i<NEWS_PERIODS.length;i++)if(NEWS_PERIODS[i]==months)return i;
    return 2;
  }
  private static TimeZone newsTimeZone(){return TimeZone.getTimeZone("Europe/Kyiv");}
  private static Date parseNewsDate(String raw){
    if(raw==null||raw.trim().isEmpty())return null;
    String value=raw.trim();
    String[] patterns={"EEE, dd MMM yyyy HH:mm:ss Z","EEE, dd MMM yyyy HH:mm Z","dd MMM yyyy HH:mm:ss Z",
      "EEE, dd MMM yyyy HH:mm:ss z","yyyy-MM-dd'T'HH:mm:ss.SSSXXX","yyyy-MM-dd'T'HH:mm:ssXXX",
      "yyyy-MM-dd'T'HH:mm:ssZ","yyyy-MM-dd'T'HH:mm:ss","yyyy-MM-dd HH:mm:ss","yyyy-MM-dd","dd.MM.yyyy","d MMMM yyyy"};
    for(String pattern:patterns)try{
      SimpleDateFormat f=new SimpleDateFormat(pattern,pattern.equals("d MMMM yyyy")?new Locale("uk","UA"):Locale.ENGLISH);
      f.setTimeZone(newsTimeZone());f.setLenient(false);
      ParsePosition pos=new ParsePosition(0);Date date=f.parse(value,pos);
      if(date!=null&&pos.getIndex()==value.length())return date;
    }catch(Exception ignored){}
    return null;
  }
  private static boolean newsDateInPeriod(String raw,int months,long now){
    if(months==0)return true;
    Date date=parseNewsDate(raw);if(date==null)return false;
    Calendar cutoff=Calendar.getInstance(newsTimeZone());cutoff.setTimeInMillis(now);
    cutoff.set(Calendar.HOUR_OF_DAY,0);cutoff.set(Calendar.MINUTE,0);cutoff.set(Calendar.SECOND,0);cutoff.set(Calendar.MILLISECOND,0);
    cutoff.add(Calendar.MONTH,-months);
    return date.getTime()>=cutoff.getTimeInMillis()&&date.getTime()<=now;
  }
  private boolean newsInPeriod(ScreenNews item){return newsDateInPeriod(item.date,NEWS_PERIODS[newsPeriodIndex()],System.currentTimeMillis());}
  private ArrayList<ScreenNews> eligibleScreenNews(){
    ArrayList<ScreenNews> result=new ArrayList<>();
    for(ScreenNews item:screenNews)if(newsInPeriod(item))result.add(item);
    return result;
  }
  private String filteredTickerNews(){
    ArrayList<String> titles=new ArrayList<>();
    for(ScreenNews item:tickerNewsSource)if(newsInPeriod(item)){titles.add(item.title);if(titles.size()>=20)break;}
    return titles.isEmpty()?"":TextUtils.join("     ●     ",titles)+"     ●     ";
  }
  private void restoreDatedTickerNews(){
    if(getPreferences(0).getInt("news_cache_version",0)!=NEWS_CACHE_VERSION)return;
    try{
      JSONArray array=new JSONArray(getPreferences(0).getString("news_dated_cache","[]"));
      for(int i=0;i<array.length();i++){
        JSONObject item=array.getJSONObject(i);String title=item.optString("title","");
        if(!title.isEmpty())tickerNewsSource.add(new ScreenNews(title,title,"","","",item.optString("date","")));
      }
    }catch(Exception ignored){}
  }
  private void applyNewsPeriod(){
    String joined=filteredTickerNews();boolean changed=!cachedNews.equals(joined);
    cachedNews=joined;pendingNews=null;
    ArrayList<ScreenNews> eligible=eligibleScreenNews();HashSet<String> ids=new HashSet<>();
    for(ScreenNews item:eligible)ids.add(item.id);
    displayedNewsIds.retainAll(ids);
    if(screenNewsShowing&&!inManual()&&!ids.contains(activeScreenNewsUrl))finishScreenNews();
    if(changed)updateVisibility();
  }
  private void checkNewsFilterDay(){
    Calendar c=Calendar.getInstance(newsTimeZone());
    String day=c.get(Calendar.YEAR)+"-"+c.get(Calendar.DAY_OF_YEAR);
    if(!day.equals(newsFilterDay)){newsFilterDay=day;applyNewsPeriod();}
  }
  private String formatNewsDate(String raw){
    Date parsed=parseNewsDate(raw);
    if(parsed==null)return raw==null?"":raw;
    SimpleDateFormat output=new SimpleDateFormat("d MMMM yyyy 'року'",new Locale("uk","UA"));
    output.setTimeZone(newsTimeZone());return output.format(parsed);
  }

  private Uri newsBackgroundUri(){
    if(dataFolder==null)return null;
    try{
      Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(dataFolder,DocumentsContract.getTreeDocumentId(dataFolder));
      try(Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
        if(c!=null)while(c.moveToNext())if("News".equalsIgnoreCase(c.getString(1))&&DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))){
          Uri folderUri=DocumentsContract.buildDocumentUriUsingTree(dataFolder,c.getString(0));
          Uri files=DocumentsContract.buildChildDocumentsUriUsingTree(dataFolder,c.getString(0));
          try(Cursor pics=getContentResolver().query(files,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(pics!=null)while(pics.moveToNext())if("background.jpg".equalsIgnoreCase(pics.getString(1))||"background.png".equalsIgnoreCase(pics.getString(1)))
              return DocumentsContract.buildDocumentUriUsingTree(dataFolder,pics.getString(0));
          }
        }
      }
    }catch(Exception ignored){}
    return null;
  }

  private String absoluteArticleImage(String src,String articleUrl){
    if(src==null)return "";
    src=android.text.Html.fromHtml(src,android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
    if(src.isEmpty()||src.startsWith("data:")||src.startsWith("javascript:"))return "";
    try{
      URL u=new URL(new URL(articleUrl),src.startsWith("//")?"https:"+src:src);
      String host=u.getHost().toLowerCase(java.util.Locale.ROOT);
      if(!host.equals("malinapk.net")&&!host.endsWith(".malinapk.net"))return "";
      String path=u.getPath().toLowerCase(java.util.Locale.ROOT);
      if(path.contains("logo")||path.contains("icon")||path.contains("avatar")||path.contains("banner")||path.contains("sprite"))return "";
      return u.toString();
    }catch(Exception ignored){return "";}
  }

  // Find the actual article content, not its RSS summary or the site's navigation.
  // The depth scan keeps nested div/section/paragraph markup intact.
  private String articleContentHtml(String html){
    String cleaned=html.replaceAll("(?is)<(?:script|style|noscript|svg|nav|footer|header|aside)\\b[^>]*>.*?</(?:script|style|noscript|svg|nav|footer|header|aside)>"," ");
    Pattern start=Pattern.compile("(?is)<(article|div|section)\\b([^>]*)>");
    Matcher m=start.matcher(cleaned);
    String best="";int bestScore=-1;
    while(m.find()){
      String attrs=m.group(2).toLowerCase(java.util.Locale.ROOT);
      boolean candidate=attrs.matches("(?s).*(?:articlebody|article-body|article-content|entry-content|news-content|news-single-item|news-detail|news-text-wrap|news-body|news-single|itemfulltext|fulltext|field-name-body|post-content|item-page|article-text|news-text|com-content-article|itemprop).*");
      if(!candidate&&!"article".equalsIgnoreCase(m.group(1)))continue;
      int pos=m.end(),depth=1;
      Pattern tag=Pattern.compile("(?is)</?(?:article|div|section)\\b[^>]*>");
      Matcher nested=tag.matcher(cleaned);nested.region(pos,cleaned.length());
      while(depth>0&&nested.find()){
        if(nested.group().startsWith("</"))depth--;else depth++;
      }
      if(depth!=0)continue;
      String chunk=cleaned.substring(pos,nested.start());
      String text=articlePlain(chunk);
      int score=text.length();
      if(attrs.contains("comment")||attrs.contains("related")||attrs.contains("sidebar")||attrs.contains("teaser")||attrs.contains("preview"))score=0;
      // Prefer the site's news article body, rather than a short listing excerpt.
      if(attrs.contains("news-single-item")||attrs.contains("news-text-wrap")||attrs.contains("article-body")||attrs.contains("article-content"))score+=10000;
      if(score>bestScore){best=chunk;bestScore=score;}
    }
    if(bestScore>=80)return best;
    Matcher body=Pattern.compile("(?is)<main\\b[^>]*>(.*?)</main>").matcher(cleaned);
    if(body.find())return body.group(1);
    return best;
  }

  private String articleFromStructuredData(String html){
    Matcher scripts=Pattern.compile("(?is)<script\\b[^>]*type\\s*=\\s*['\"]application/ld\\+json['\"][^>]*>(.*?)</script>").matcher(html);
    while(scripts.find())try{
      String raw=scripts.group(1).trim();
      Object root=raw.startsWith("[")?new JSONArray(raw):new JSONObject(raw);
      String body=findArticleBody(root);
      if(body.length()>160)return articlePlain(body);
    }catch(Exception ignored){}
    return "";
  }
  private String findArticleBody(Object node){
    if(node instanceof JSONObject){
      JSONObject o=(JSONObject)node;
      String body=o.optString("articleBody","");if(body.length()>160)return body;
      java.util.Iterator<String> keys=o.keys();while(keys.hasNext()){
        String found=findArticleBody(o.opt(keys.next()));if(found.length()>160)return found;
      }
    }else if(node instanceof JSONArray){
      JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++){
        String found=findArticleBody(a.opt(i));if(found.length()>160)return found;
      }
    }
    return "";
  }

  private String articlePlain(String html){
    String t=html.replaceAll("(?is)<(?:script|style|noscript|form|button|iframe|nav|footer|aside)\\b[^>]*>.*?</(?:script|style|noscript|form|button|iframe|nav|footer|aside)>"," ");
    t=t.replaceAll("(?is)<img\\b[^>]*>"," ");
    t=t.replaceAll("(?i)<br\\s*/?>","\n");
    t=t.replaceAll("(?i)</(?:p|div|h[1-6]|li|blockquote|section)\\s*>","\n\n");
    t=Html.fromHtml(t,Html.FROM_HTML_MODE_LEGACY).toString();
    t=t.replace((char)160,' ').replaceAll("[ \\t]+"," ").replaceAll(" *\\n *","\n").replaceAll("\\n{3,}","\n\n").trim();
    return t;
  }

  private android.graphics.Bitmap fetchNewsBitmap(String url){
    HttpURLConnection c=null;
    try{
      c=(HttpURLConnection)new URL(url).openConnection();
      c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(true);
      c.setRequestProperty("User-Agent","Mozilla/5.0 (Android; MalinForest Kiosk)");
      c.setRequestProperty("Referer","https://malinapk.net/");
      try(InputStream in=c.getInputStream()){
        // Downsample large images before caching to avoid memory pressure.
        android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
        opts.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
        return android.graphics.BitmapFactory.decodeStream(in,null,opts);
      }
    }catch(Exception ignored){return null;}
    finally{if(c!=null)c.disconnect();}
  }

  private void requestNewsBitmap(String url){
    if(url==null||!url.startsWith("https://"))return;
    synchronized(newsImageMemory){if(newsImageMemory.get(url)!=null)return;}
    if(!newsImagesLoading.add(url))return;
    newsImageWorkers.execute(()->{
      try{
        android.graphics.Bitmap bmp=fetchNewsBitmap(url);
        if(bmp!=null){
          synchronized(newsImageMemory){newsImageMemory.put(url,bmp);}
          runOnUiThread(()->{
            if(screenNewsShowing&&activeNewsPhotoView!=null
                &&activeNewsPhotoIndex<activeNewsPhotos.size()
                &&url.equals(activeNewsPhotos.get(activeNewsPhotoIndex)))
              activeNewsPhotoView.setImageBitmap(bmp);
          });
        }
      }finally{newsImagesLoading.remove(url);}
    });
  }

  private void displayNewsPhoto(ImageView photo,String url){
    if(url==null||!url.startsWith("https://"))return;
    android.graphics.Bitmap ready;
    synchronized(newsImageMemory){ready=newsImageMemory.get(url);}
    if(ready!=null){photo.setImageBitmap(ready);return;}
    requestNewsBitmap(url);
  }

  // One cover per article, always from the article's og:image metadata.
  // Metadata and the cover are fetched while videos are playing, never on the UI thread.
  private void prefetchUpcomingNewsPhotos(){
    int count=0;
    for(ScreenNews news:screenNews){
      if(!newsInPeriod(news)||displayedNewsIds.contains(news.id))continue;
      if(count++>=10)break;
      if(news.id==null||!news.id.startsWith("https://malinapk.net/"))continue;
      newsImageWorkers.execute(()->{
        try{
          String cover=absoluteArticleImage(news.image,news.id);
          if(cover.isEmpty()){
            String page=fetch(news.id);
            cover=absoluteArticleImage(extractMeta(page,"og:image"),news.id);
            if(!cover.isEmpty())news.image=cover;
          }
          if(!cover.isEmpty()){
            // Download directly here to avoid blocking the same worker pool
            // with nested requests for a bitmap.
            boolean cached;
            synchronized(newsImageMemory){cached=newsImageMemory.get(cover)!=null;}
            if(!cached&&newsImagesLoading.add(cover)){
              try{
                android.graphics.Bitmap bmp=fetchNewsBitmap(cover);
                if(bmp!=null){
                  synchronized(newsImageMemory){newsImageMemory.put(cover,bmp);}
                  final String readyUrl=cover;
                  runOnUiThread(()->{
                    if(screenNewsShowing&&activeNewsPhotoView!=null
                        &&activeNewsPhotos.contains(readyUrl))activeNewsPhotoView.setImageBitmap(bmp);
                  });
                }
              }finally{newsImagesLoading.remove(cover);}
            }
          }
        }catch(Exception ignored){}
      });
    }
  }

  private void loadNewsPhoto(ImageView photo,ScreenNews news){
    activeNewsPhotoView=photo;
    activeNewsPhotos.clear();activeNewsPhotoIndex=0;
    String cover=absoluteArticleImage(news.image,news.id);
    if(!cover.isEmpty()){
      activeNewsPhotos.add(cover);
      displayNewsPhoto(photo,cover);
    }else{
      // If metadata discovery is still running, show the cover when it arrives.
      newsImageWorkers.execute(()->{
        try{
          String page=fetch(news.id);
          String discovered=absoluteArticleImage(extractMeta(page,"og:image"),news.id);
          if(discovered.isEmpty())return;
          news.image=discovered;
          runOnUiThread(()->{
            if(screenNewsShowing&&activeNewsPhotoView==photo
                &&news.id.equals(activeScreenNewsUrl)){
              activeNewsPhotos.clear();activeNewsPhotos.add(discovered);
              displayNewsPhoto(photo,discovered);
            }
          });
        }catch(Exception ignored){}
      });
    }
  }

  private void setupScreenNewsPanel(){
    screenNewsPanel=new FrameLayout(this);
    screenNewsPanel.setBackgroundColor(0xFF10261B);
    screenNewsPanel.setVisibility(View.GONE);
    videoLayer.addView(screenNewsPanel,new FrameLayout.LayoutParams(-1,-1));
  }

  private String extractMeta(String html,String property){
    java.util.regex.Matcher tag=java.util.regex.Pattern.compile("(?is)<meta\\b[^>]*>").matcher(html);
    while(tag.find()){
      String t=tag.group();
      if(!t.matches("(?is).*(?:name|property)\\s*=\\s*['\\\"]"+java.util.regex.Pattern.quote(property)+"['\\\"].*"))continue;
      java.util.regex.Matcher value=java.util.regex.Pattern.compile("(?is)content\\s*=\\s*['\\\"]([^'\\\"]*)['\\\"]").matcher(t);
      if(value.find())return plain(value.group(1));
    }
    return "";
  }
  private String absoluteNewsUrl(String href){
    if(href.startsWith("https://malinapk.net/"))return href;
    if(href.startsWith("/"))return "https://malinapk.net"+href;
    if(href.startsWith("novini/"))return "https://malinapk.net/"+href;
    return "";
  }
  private void refreshScreenNews(){
    long now=System.currentTimeMillis();
    if(now-newsRefreshAt<30000)return;
    newsRefreshAt=now;
    new Thread(()->{
      final ArrayList<ScreenNews> fresh=new ArrayList<>();
      String error="";
      try{
        // The site's official RSS is preferable to scraping links from HTML.
        String xml=fetch("https://malinapk.net/rss.xml");
        org.xmlpull.v1.XmlPullParser parser=android.util.Xml.newPullParser();
        parser.setInput(new java.io.StringReader(xml));
        boolean inItem=false;
        String title="",link="",description="",date="",photo="";
        int event;
        while((event=parser.next())!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
          if(event==org.xmlpull.v1.XmlPullParser.START_TAG){
            String tag=parser.getName();
            if("item".equalsIgnoreCase(tag)){
              inItem=true;title="";link="";description="";date="";photo="";
            }else if(inItem){
              if("enclosure".equalsIgnoreCase(tag)){
                String type=parser.getAttributeValue(null,"type");
                if(type!=null&&type.startsWith("image/"))photo=parser.getAttributeValue(null,"url");
              }else if("title".equalsIgnoreCase(tag))title=parser.nextText();
              else if("link".equalsIgnoreCase(tag))link=parser.nextText();
              else if("description".equalsIgnoreCase(tag))description=parser.nextText();
              else if("pubDate".equalsIgnoreCase(tag))date=parser.nextText();
            }
          }else if(event==org.xmlpull.v1.XmlPullParser.END_TAG&&"item".equalsIgnoreCase(parser.getName())&&inItem){
            if(!link.isEmpty()&&!title.isEmpty())fresh.add(new ScreenNews(link,plain(title),plain(description),photo,"MALINAPK.NET",date));
            inItem=false;if(fresh.size()>=30)break;
          }
        }
      }catch(Exception e){error=e.getClass().getSimpleName()+": "+e.getMessage();}
      if(fresh.isEmpty())try{
        // Fallback: collect article URLs regardless of relative/absolute href syntax.
        String html=fetch("https://malinapk.net/novini.html");
        java.util.regex.Matcher links=java.util.regex.Pattern.compile(
          "(?is)href\\s*=\\s*['\"]([^'\"]*novini/novina/article/[^'\"]+?\\.html)[^'\"]*['\"]").matcher(html);
        java.util.LinkedHashSet<String> urls=new java.util.LinkedHashSet<>();
        while(links.find()&&urls.size()<20)urls.add(absoluteNewsUrl(links.group(1)));
        for(String url:urls){
          try{
            String page=fetch(url);
            String title=extractMeta(page,"og:title");
            if(title.isEmpty()){
              java.util.regex.Matcher heading=java.util.regex.Pattern.compile("(?is)<h[12][^>]*>(.*?)</h[12]>").matcher(page);
              if(heading.find())title=plain(heading.group(1));
            }
            if(title.isEmpty())continue;
            String description=extractMeta(page,"og:description");
            if(description.isEmpty())description=extractMeta(page,"description");
            String photo=extractMeta(page,"og:image");
            if(photo.startsWith("/"))photo="https://malinapk.net"+photo;
            if(description.length()>420)description=description.substring(0,417)+"…";
            String date=extractMeta(page,"article:published_time");
            if(date.isEmpty())date=extractMeta(page,"datePublished");
            if(date.isEmpty())date=extractMeta(page,"DC.date.issued");
            if(date.isEmpty()){
              Matcher published=Pattern.compile("(?is)\\bdatePublished[\"']?\\s*[:=]\\s*[\"']([^\"']+)[\"']").matcher(page);
              if(published.find())date=published.group(1);
            }
            fresh.add(new ScreenNews(url,title,description,photo,"MALINAPK.NET",date));
          }catch(Exception ignored){}
        }
      }catch(Exception e){error=e.getClass().getSimpleName()+": "+e.getMessage();}
      final String finalError=error;
      runOnUiThread(()->{
        if(!fresh.isEmpty()){
          screenNews.clear();screenNews.addAll(fresh);
          HashSet<String> current=new HashSet<>();
          for(ScreenNews n:fresh)current.add(n.id);
          displayedNewsIds.retainAll(current);
          applyNewsPeriod();prefetchUpcomingNewsPhotos();
          if(manualMode==MANUAL_NEWS&&manualNews.isEmpty()){
            manualNews.addAll(eligibleScreenNews());
            if(!manualNews.isEmpty()){manualIndex=0;renderManual();}
          }
        }
        getPreferences(0).edit().putString("screen_news_status",
          fresh.isEmpty()?"Новин не завантажено. "+finalError:"Завантажено новин: "+fresh.size()).apply();
      });
    }).start();
  }
  private void updateNewsTextFlow(){
    if(!screenNewsShowing||screenNewsText==null||screenNewsText.getWidth()<=0)return;
    int width=screenNewsText.getWidth(),height=screenNewsText.getHeight();
    int floatWidth=0,floatTop=0,floatHeight=0;
    String side="left";
    if(alertTile!=null&&alertTile.getVisibility()==View.VISIBLE&&height>0){
      int[] textPos=new int[2],mapPos=new int[2];
      screenNewsText.getLocationOnScreen(textPos);
      alertTile.getLocationOnScreen(mapPos);
      int left=mapPos[0]-textPos[0],top=mapPos[1]-textPos[1];
      int right=left+alertTile.getWidth(),bottom=top+alertTile.getHeight();
      if(right>0&&left<width&&bottom>0&&top<height){
        int gap=dp(12);
        // A CSS float reserves only the occupied area; the remaining lines flow around it.
        if(left+right<width){side="left";floatWidth=Math.min(width,Math.max(0,right+gap));}
        else{side="right";floatWidth=Math.min(width,Math.max(0,width-left+gap));}
        floatTop=Math.max(0,top);
        floatHeight=Math.min(height-floatTop,Math.max(0,bottom-floatTop+gap));
      }
    }
    float density=getResources().getDisplayMetrics().density;
    String floatHtml="";
    if(floatWidth>0&&floatHeight>0){
      // The float occupies the full text height, but shape-outside excludes ONLY
      // the map's actual vertical interval. Lines above and below use full width.
      float topCss=floatTop/density;
      float bottomCss=(floatTop+floatHeight)/density;
      floatHtml="<div style='float:"+side+";width:"+(floatWidth/density)+"px;height:"+(height/density)+"px;"
        +"shape-outside:polygon(0 "+topCss+"px,100% "+topCss+"px,100% "+bottomCss+"px,0 "+bottomCss+"px);"
        +"shape-margin:0px;pointer-events:none'></div>";
    }
    String title=android.text.TextUtils.htmlEncode(screenNewsTitle);
    String body=android.text.TextUtils.htmlEncode(screenNewsBody).replace("\n","<br>");
    String html="<!doctype html><html lang='uk'><head><meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'>"
      +"<style>html,body{margin:0;padding:0;overflow:hidden;background:transparent;color:#f4f8f3;font-family:sans-serif;}"
      +"body{padding:8px 16px 12px 8px;box-sizing:border-box;}h1{font-size:27px;line-height:1.22;margin:0 0 18px;font-weight:700;}"
      +"p{font-size:18px;line-height:1.32;margin:0;white-space:normal;}div{box-sizing:border-box;}</style></head><body>"
      +floatHtml+"<h1>"+title+"</h1><p>"+body+"</p></body></html>";
    screenNewsText.loadDataWithBaseURL("https://malinapk.net/",html,"text/html","UTF-8",null);
  }

  // Strip the site's trailing publication/age/navigation block, not the article itself.
  // Shared by the automatic and manual news cards, including the RSS fallback.
  private static String stripNewsFooter(String content){
    if(content==null)return "";
    String text=content.replace('\u00a0',' ').replace('\u202f',' ').trim();
    String noBackLink=text.replaceFirst("(?iu)\\s*\\[?\\s*(?:[<‹«←]{1,3}\\s*:?\\s*)?повернутися\\s+до\\s+сторінки\\s+[«\"“]?новини[»\"”]?\\s*\\]?(?:\\s*\\(https?://[^)\\r\\n]+\\))?\\s*\\z","").trim();
    boolean hadBackLink=!noBackLink.equals(text);
    String publication="\\d{1,2}\\.\\d{1,2}\\.\\d{4}\\s+\\d{1,2}:\\d{2}";
    String noAge=noBackLink.replaceFirst("(?iu)\\s*(?:"+publication+"\\s*)?давність\\s+новини\\s*:\\s*[^\\r\\n]*\\z","").trim();
    if(hadBackLink||!noAge.equals(noBackLink)){
      // Some pages put the timestamp on its own line before the return link.
      if(noAge.equals(noBackLink))noAge=noAge.replaceFirst("\\s*"+publication+"\\s*\\z","").trim();
    }
    return noAge;
  }

  private void loadFullNewsText(ScreenNews item){
    if(item.id==null||!item.id.startsWith("https://malinapk.net/"))return;
    new Thread(()->{
      try{
        String html=fetch(item.id);
        String article=articleContentHtml(html);
        String content=stripNewsFooter(articleFromStructuredData(html));
        if(content.length()<160)content=stripNewsFooter(articlePlain(article));
        // A short RSS teaser must never replace a longer article body.
        if(content.length()<160){
          Matcher main=Pattern.compile("(?is)<main\\b[^>]*>(.*?)</main>").matcher(html);
          if(main.find()){
            String mainText=stripNewsFooter(articlePlain(main.group(1)));
            if(mainText.length()>content.length())content=mainText;
          }
        }
        // Clean navigation, duplicate title and missing-image markers from article text.
        content=content.replaceAll("(?im)^\\s*(?:[<«]?\\s*Попередня новина|Наступна новина\\s*[>»]?)\\s*$","");
        content=content.replaceAll("(?im)^\\s*(?:\\[?об.?\\]?|🖼|￼)\\s*$","");
        String repeatedTitle=item.title==null?"":item.title.trim();
        if(!repeatedTitle.isEmpty()){
          String normalizedTitle=repeatedTitle.replaceAll("[\\s!?.:«»\"'–—-]+","");
          StringBuilder clean=new StringBuilder();
          for(String line:content.split("\\n",-1)){
            if(line.trim().replaceAll("[\\s!?.:«»\"'–—-]+","").equalsIgnoreCase(normalizedTitle))continue;
            clean.append(line).append('\n');
          }
          content=clean.toString().trim();
        }
        final String full=content.replaceAll("\\n{3,}","\\n\\n").trim();
        runOnUiThread(()->{
          if(!screenNewsShowing||screenNewsText==null||!item.id.equals(activeScreenNewsUrl)||!item.title.equals(screenNewsTitle))return;
          if(!full.isEmpty()){
            screenNewsBody=full;
            updateNewsTextFlow();
          }

        });
      }catch(Exception ignored){}
    }).start();
  }

  private void showScreenNews(){
    if(inManual()||youtubeReplacesBackground()||screenNewsShowing)return;
    ArrayList<ScreenNews> eligible=eligibleScreenNews();
    if(eligible.isEmpty())return;
    ScreenNews selected=null;
    for(ScreenNews item:eligible)if(!displayedNewsIds.contains(item.id)){selected=item;break;}
    if(selected==null){displayedNewsIds.clear();selected=eligible.get(0);}
    displayedNewsIds.add(selected.id);
    prefetchUpcomingNewsPhotos();
    completedVideosSinceNews=0;
    renderScreenNews(selected);
  }
  private void renderScreenNews(ScreenNews selected){
    screenNewsShowing=true;
    activeScreenNewsUrl=selected.id;
    applyAlertAppearance();
    video.pause();
    screenNewsPanel.removeAllViews();
    screenNewsPanel.setVisibility(View.VISIBLE);
    screenNewsPanel.bringToFront();
    if(seasonVideoOverlay!=null)seasonVideoOverlay.bringToFront();
    if(!inManual()&&youtubeTile!=null&&youtubeTile.getParent()==root&&!youtubeAudioOnly()){
      youtubeTile.bringToFront();
      if(alertTile!=null)alertTile.bringToFront(); // Preserve the alert map's priority.
    }
    resumeYoutubeIfHome();
    screenNewsPanel.setOnClickListener(v->openDisplayedNews());
    updateSeasonVisibility();
    if(gamesButton!=null){
      gamesButton.setVisibility(!inManual()&&gamesAvailable()&&getPreferences(0).getBoolean("screen_news_games_button",false)?View.VISIBLE:View.GONE);
      gamesButton.bringToFront();
    }
    setTouchPromptVisible(!inManual());

    LinearLayout outer=new LinearLayout(this);
    outer.setOrientation(LinearLayout.VERTICAL);
    outer.setOnClickListener(v->openDisplayedNews());
    outer.setPadding(dp(35),dp(105),dp(35),dp(inManual()?85:65));
    if(newsBackgroundBitmap==null)newsBackgroundBitmap=bundledBitmap("News/background.png");
    if(newsBackgroundBitmap==null){
      // Older installations can still use their external background if the APK asset is unavailable.
      Uri bgUri=newsBackgroundUri();
      if(bgUri!=null)try(InputStream in=getContentResolver().openInputStream(bgUri)){
        newsBackgroundBitmap=BitmapFactory.decodeStream(in);
      }catch(Exception ignored){}
    }
    if(newsBackgroundBitmap!=null){
      ImageView background=new ImageView(this);
      background.setImageBitmap(newsBackgroundBitmap);
      background.setScaleType(ImageView.ScaleType.CENTER_CROP);
      screenNewsPanel.addView(background,new FrameLayout.LayoutParams(-1,-1));
    }
    View shade=new View(this);shade.setBackgroundColor(0xB510261B);
    screenNewsPanel.addView(shade,new FrameLayout.LayoutParams(-1,-1));
    screenNewsPanel.addView(outer,new FrameLayout.LayoutParams(-1,-1));

    TextView ribbon=label("  ЛІСОВІ НОВИНИ  •  "+selected.source+"  •  "+formatNewsDate(selected.date)+"  ",15,true);
    ribbon.setTextColor(0xFFFFD992);ribbon.setBackgroundColor(0xFF244936);
    ribbon.setPadding(dp(12),dp(10),dp(12),dp(10));
    outer.addView(ribbon,new LinearLayout.LayoutParams(-1,-2));

    LinearLayout body=new LinearLayout(this);
    body.setOrientation(LinearLayout.HORIZONTAL);
    body.setGravity(Gravity.TOP);
    LinearLayout.LayoutParams bodyParams=new LinearLayout.LayoutParams(-1,0,1);
    bodyParams.topMargin=dp(20);outer.addView(body,bodyParams);

    screenNewsTitle=selected.title;
    screenNewsBody=stripNewsFooter(selected.description);
    screenNewsText=new WebView(this);
    screenNewsText.setBackgroundColor(Color.TRANSPARENT);
    screenNewsText.getSettings().setJavaScriptEnabled(false);
    screenNewsText.getSettings().setDefaultTextEncodingName("UTF-8");
    screenNewsText.setVerticalScrollBarEnabled(false);
    screenNewsText.setOnTouchListener((v,e)->{
      if(e.getAction()==MotionEvent.ACTION_UP){openDisplayedNews();return true;}
      return true;
    });
    body.addView(screenNewsText,new LinearLayout.LayoutParams(0,-1,1.05f));
    screenNewsText.post(()->updateNewsTextFlow());
    FrameLayout photoHolder=new FrameLayout(this);
    photoHolder.setBackgroundColor(0x55244936);
    photoHolder.setOnClickListener(v->openDisplayedNews());
    body.addView(photoHolder,new LinearLayout.LayoutParams(0,-1,1f));
    ImageView photo=new ImageView(this);
    photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
    photoHolder.addView(photo,new FrameLayout.LayoutParams(-1,-1));
    loadNewsPhoto(photo,selected);
    loadFullNewsText(selected);
    // The legacy animated prompt belongs exclusively to automatic playback.
    setTouchPromptVisible(!inManual());
    if(!inManual()&&prompt!=null)prompt.bringToFront();
    screenNewsPanel.setAlpha(0f);
    screenNewsPanel.animate().alpha(1f).setDuration(450).start();
    int seconds=Math.max(15,Math.min(300,getPreferences(0).getInt("screen_news_seconds",60)));
    handler.removeCallbacks(closeScreenNews);
    if(!inManual())handler.postDelayed(closeScreenNews,seconds*1000L);
  }
  private void finishScreenNews(){
    if(!screenNewsShowing)return;
    screenNewsShowing=false;
    applyAlertAppearance();
    handler.removeCallbacks(closeScreenNews);
    handler.removeCallbacks(nextNewsPhoto);
    activeNewsPhotos.clear();activeNewsPhotoView=null;
    screenNewsPanel.setVisibility(View.GONE);
    WebView oldNewsText=screenNewsText;
    screenNewsPanel.removeAllViews();
    screenNewsText=null;
    if(inManual()&&oldNewsText!=null)oldNewsText.destroy();
    setTouchPromptVisible(!inManual());
    if(gamesButton!=null)gamesButton.setVisibility(!inManual()&&gamesAvailable()?View.VISIBLE:View.GONE);
    updateSeasonVisibility();
    if(!siteOpen&&!birthdayShowing&&!silenceActive&&gameOverlay==null)playCurrent();
  }

  private void updateSeasonVisibility(){
    if(seasonVideoOverlay==null)return;
    boolean on=getPreferences(0).getBoolean("season_enabled",false);
    boolean videoVisible=!siteOpen&&!birthdayShowing&&!silenceActive&&gameOverlay==null;
    seasonVideoOverlay.setVisibility(on&&videoVisible?View.VISIBLE:View.GONE);
    if(birthdayOverlay!=null){
      for(int i=0;i<birthdayOverlay.getChildCount();i++){
        View v=birthdayOverlay.getChildAt(i);
        if(v instanceof SeasonOverlayView)v.setVisibility(on&&birthdayShowing&&!silenceActive?View.VISIBLE:View.GONE);
      }
    }
  }
  private void chooseNewYearFolder(){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    startActivityForResult(i,PICK_NEW_YEAR_FOLDER);
  }
  private void seasonSettings(){
    android.content.SharedPreferences p=getPreferences(0);
    String[] seasons={"Автоматично за календарем","Зима — сніг","Весна — пелюстки","Літо — світлячки","Осінь — листя"};
    int choice=Math.max(0,Math.min(4,p.getInt("season_mode",0)));
    String[] densities={"Мало","Помірно","Багато"},speeds={"Повільно","Звичайно","Швидко"};
    int den=Math.max(0,Math.min(2,p.getInt("season_density",1)));
    int speed=Math.max(0,Math.min(2,p.getInt("season_speed",0)));
    String[] opts={
      (p.getBoolean("season_enabled",false)?"☑  ":"☐  ")+"Сезонні ефекти",
      "Пора року: "+seasons[choice],
      "Кількість частинок: "+densities[den],
      "Швидкість: "+speeds[speed],
      "Розмір частинок: "+p.getInt("season_size",100)+"%",
      (p.getBoolean("new_year_videos",false)?"☑  ":"☐  ")+"Новорічні відео",
      "Вибрати папку з новорічними відео"+(newYearFolder==null?" (не вибрано)":" (вибрано)"),
      (p.getBoolean("new_year_countdown",true)?"☑  ":"☐  ")+"Відлік до Нового року"
    };
    new GlassBuilder().setTitle("Сезонні ефекти")
      .setItems(opts,(dialog,w)->{
        if(w==0){p.edit().putBoolean("season_enabled",!p.getBoolean("season_enabled",false)).apply();updateSeasonVisibility();seasonSettings();}
        if(w==1)new GlassBuilder().setTitle("Пора року").setSingleChoiceItems(seasons,choice,(d,n)->{p.edit().putInt("season_mode",n).apply();d.dismiss();seasonSettings();}).show();
        if(w==2)new GlassBuilder().setTitle("Кількість частинок").setSingleChoiceItems(densities,den,(d,n)->{p.edit().putInt("season_density",n).apply();d.dismiss();seasonSettings();}).show();
        if(w==3)new GlassBuilder().setTitle("Швидкість").setSingleChoiceItems(speeds,speed,(d,n)->{p.edit().putInt("season_speed",n).apply();d.dismiss();seasonSettings();}).show();
        if(w==4){
          LinearLayout box=new LinearLayout(this);
          box.setOrientation(LinearLayout.VERTICAL);
          box.setPadding(dp(22),dp(12),dp(22),dp(12));
          TextView sizeLabel=new TextView(this);
          sizeLabel.setTextSize(18);
          sizeLabel.setTextColor(Color.DKGRAY);
          int savedSize=Math.max(50,Math.min(200,p.getInt("season_size",100)));
          sizeLabel.setText("Розмір: "+savedSize+"%");
          box.addView(sizeLabel);
          SeekBar sizeBar=new SeekBar(glassContext());
          sizeBar.setMax(150);
          sizeBar.setProgress(savedSize-50);
          box.addView(sizeBar);
          sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){
              sizeLabel.setText("Розмір: "+(progress+50)+"%");
            }
            @Override public void onStartTrackingTouch(SeekBar bar){}
            @Override public void onStopTrackingTouch(SeekBar bar){}
          });
          new GlassBuilder().setTitle("Розмір сезонних частинок")
            .setView(box)
            .setNeutralButton("100%",(d,buttonId)->{p.edit().putInt("season_size",100).apply();seasonSettings();})
            .setNegativeButton("Скасувати",(d,buttonId)->seasonSettings())
            .setPositiveButton("Зберегти",(d,buttonId)->{
              p.edit().putInt("season_size",sizeBar.getProgress()+50).apply();
              seasonSettings();
            }).show();
        }
        if(w==5){
          boolean active=!p.getBoolean("new_year_videos",false);
          if(active&&newYearFolder==null){Toast.makeText(this,"Спочатку виберіть папку з новорічними відео",Toast.LENGTH_LONG).show();seasonSettings();return;}
          p.edit().putBoolean("new_year_videos",active).apply();
          index=0;loadFolder(folder,true);
          if(!siteOpen&&!birthdayShowing&&!silenceActive)playCurrent();
          seasonSettings();
        }
        if(w==6)chooseNewYearFolder();
        if(w==7){p.edit().putBoolean("new_year_countdown",!p.getBoolean("new_year_countdown",true)).apply();updateNewYearCountdown();seasonSettings();}
      }).setNegativeButton("Назад",(d,w)->elementsSettings()).show();
  }
  private static String formatNewYearDays(int days){
    int last=days%10,lastTwo=days%100;
    boolean teen=lastTwo>=11&&lastTwo<=14;
    String prefix="🎄 До Нового року ";
    if(!teen&&last==1)return prefix+"залишився "+days+" день";
    if(!teen&&last>=2&&last<=4)return prefix+"залишилося "+days+" дні";
    return prefix+"залишилося "+days+" днів";
  }
  private static String formatNewYearHours(long hours){
    // Після «менше» потрібен родовий відмінок: 1 години, 21 години, 2 годин.
    String unit=hours%10==1&&hours%100!=11?" години":" годин";
    return "🎄 До Нового року залишилося менше "+hours+unit;
  }
  private void updateNewYearCountdown(){
    if(newYearCountdown==null)return;
    if(!getPreferences(0).getBoolean("new_year_countdown",true)){newYearCountdown.setVisibility(View.GONE);return;}
    Calendar now=Calendar.getInstance(TimeZone.getTimeZone("Europe/Kyiv"));
    int month=now.get(Calendar.MONTH),day=now.get(Calendar.DAY_OF_MONTH),year=now.get(Calendar.YEAR);
    String value="";
    if(month==Calendar.DECEMBER){
      Calendar next=Calendar.getInstance(TimeZone.getTimeZone("Europe/Kyiv"));
      next.clear();next.set(year+1,Calendar.JANUARY,1,0,0,0);
      long remaining=Math.max(0,next.getTimeInMillis()-now.getTimeInMillis());
      if(day==31){
        long hours=remaining/3600000L;
        // "менше N годин" має залишатися математично правдивим, навіть рівно о 09:00.
        value=formatNewYearHours(hours+1);
      }else{
        int days=(int)Math.ceil(remaining/86400000.0);
        value=formatNewYearDays(days);
      }
    }else if(month==Calendar.JANUARY&&day==1)value="🎉 З Новим "+year+" роком!";
    newYearCountdown.setText(value);
    newYearCountdown.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
  }

  private void scheduleSettings(){
    String[] opts={"Розклад привітань","Хвилина мовчання","Час бездіяльності",
      "Таймер бездіяльності у грі","Час зміни верхньої панелі"};
    new GlassBuilder().setTitle("Розклад та час").setItems(opts,(d,w)->{
      if(w==0)birthdaySettings();
      if(w==1)silenceSettings();
      if(w==2)mainIdleSettings();
      if(w==3)gameTimeoutSettings();
      if(w==4)topIntervalSettings();
    }).setNegativeButton("Назад",(d,w)->settings()).show();
  }
  private void mediaSettings(){
    boolean stretch=getPreferences(0).getBoolean("stretch_video",true);
    String[] opts={(stretch?"☑  ":"☐  ")+"Розтягувати відео","Регулювання звуку"};
    new GlassBuilder().setTitle("Звуки та відео").setItems(opts,(d,w)->{
      if(w==0){boolean on=!getPreferences(0).getBoolean("stretch_video",true);
        getPreferences(0).edit().putBoolean("stretch_video",on).apply();video.setStretchMode(on);layoutYoutube();
        mediaSettings();}
      if(w==1)volumeSettings();
    }).setNegativeButton("Назад",(d,w)->settings()).show();
  }
  @Override protected void onActivityResult(int request,int result,Intent data){
    super.onActivityResult(request,result,data);
    if(request==PICK_DATA&&result==RESULT_OK&&data!=null){
      Uri uri=data.getData();try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
      if(!Objects.equals(dataFolder,uri)){youtubeExcelRequest++;excelYoutubeIds.clear();youtubeExcelStatus="ще не прочитано";refreshYoutubeMode(false);}
      dataFolder=uri;getPreferences(0).edit().putString("data_folder",uri.toString()).apply();loadData();return;
    }
    if(request==PICK_NEW_YEAR_FOLDER&&result==RESULT_OK&&data!=null){
      Uri uri=data.getData();try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
      newYearFolder=uri;getPreferences(0).edit().putString("new_year_folder",uri.toString()).apply();
      if(getPreferences(0).getBoolean("new_year_videos",false)){index=0;loadFolder(folder,true);if(!siteOpen&&!birthdayShowing&&!silenceActive)playCurrent();}
      seasonSettings();return;
    }
    if(request==PICK_FOLDER&&result==RESULT_OK&&data!=null){
      Uri uri=data.getData();try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
      folder=uri;getPreferences(0).edit().putString("folder",uri.toString()).apply();loadFolder(uri,true);index=0;
      if(!siteOpen)playCurrent();
    }
  }
  private void loadFolder(Uri tree,boolean notify){
    ArrayList<Uri> found=new ArrayList<>();
    boolean holiday=getPreferences(0).getBoolean("new_year_videos",false)&&newYearFolder!=null;
    Uri selected=holiday?newYearFolder:tree;
    if(selected==null){playlist.clear();return;}
    try{
      Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(selected,DocumentsContract.getTreeDocumentId(selected));
      try(Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
        if(c!=null){ArrayList<String[]> entries=new ArrayList<>();
          while(c.moveToNext()){String mime=c.getString(1),name=c.getString(2);
            if(name!=null&&((mime!=null&&mime.startsWith("video/"))||name.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|mkv|webm|3gp|mov)$")))
              entries.add(new String[]{c.getString(0),name});}
          Collections.sort(entries,(a,b)->a[1].compareToIgnoreCase(b[1]));
          for(String[] e:entries)found.add(DocumentsContract.buildDocumentUriUsingTree(selected,e[0]));
        }
      }
      if(holiday&&found.isEmpty()&&tree!=null){
        getPreferences(0).edit().putBoolean("new_year_videos",false).apply();
        Toast.makeText(this,"Новорічна папка порожня. Повертаємо звичайні відео.",Toast.LENGTH_LONG).show();
        loadFolder(tree,notify);return;
      }
      playlist.clear();playlist.addAll(found);if(index>=playlist.size())index=0;
      if(notify)Toast.makeText(this,"Знайдено відео: "+playlist.size(),Toast.LENGTH_SHORT).show();
    }catch(Exception ex){if(notify)Toast.makeText(this,"Не вдалося прочитати папку. Виберіть її знову.",Toast.LENGTH_LONG).show();}
  }
  private String fetch(String url) throws Exception{
    HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
    c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(true);
    c.setRequestProperty("User-Agent","Mozilla/5.0 (Android; MalinForest Kiosk)");
    try(InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){
      byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>2500000)break;}
      return b.toString("UTF-8");
    }finally{c.disconnect();}
  }
  private void loadWeather(){new Thread(()->{
    String w="Малин · погода недоступна",f="Перевірте інтернет";
    try{
      JSONObject json=new JSONObject(fetch(WEATHER_URL));JSONObject current=json.getJSONObject("current");
      double temp=current.getDouble("temperature_2m");int code=current.getInt("weather_code");
      w="Малин  "+symbol(code)+"  "+degrees(temp)+"°C";
      JSONObject hourly=json.getJSONObject("hourly");JSONArray times=hourly.getJSONArray("time"),temps=hourly.getJSONArray("temperature_2m");
      String today=todayKey();StringBuilder sb=new StringBuilder();int[] hours={9,14,19};String[] names={"Ранок","День","Вечір"};
      for(int j=0;j<hours.length;j++){String sought=today+String.format(Locale.US,"T%02d:00",hours[j]);
        for(int i=0;i<times.length();i++)if(times.getString(i).equals(sought)){
          if(sb.length()>0)sb.append("   ·   ");sb.append(names[j]).append(" ").append(degrees(temps.getDouble(i))).append("°");break;
        }
      }f=sb.toString();
    }catch(Exception ignored){}
    final String ww=w,ff=f;runOnUiThread(()->{weather.setText(ww);forecast.setText(ff);});
  }).start();}
  // A rule-based fact ticker: never invent details not present in the feed.
  private boolean clickbait(String s){
    String v=s.toLowerCase(new Locale("uk","UA"));
    return v.contains("стало відомо")||v.contains("що відомо")||v.contains("що буде")||
      v.contains("читайте")||v.contains("подробиц")||v.contains("експерти розповіли")||
      v.contains("шокув")||v.contains("гороскоп")||v.contains("рецепт")||
      v.contains("назвали причину")||v.contains("все, що потрібно знати")||
      v.endsWith("?");
  }
  private String factText(String title,String description){
    String t=plain(title).replaceAll("\\s+"," ").trim();
    String d=plain(description).replaceAll("\\s+"," ").trim();
    // The description often begins with a clickbait title. Prefer a complete factual sentence.
    String[] sentences=d.split("(?<=[.!?])\\s+");
    String chosen="";
    for(String sentence:sentences){
      String candidate=sentence.trim();
      if(candidate.length()<42||candidate.length()>210||clickbait(candidate))continue;
      if(candidate.contains("©")||candidate.toLowerCase(Locale.ROOT).contains("tsn.ua"))continue;
      if(candidate.matches(".*[.!]$")){chosen=candidate;break;}
    }
    // Clear, self-contained factual titles are better than vague descriptions.
    if(!clickbait(t)&&t.length()>=38&&t.length()<=170&&
       (t.matches(".*[0-9].*")||t.matches("(?iu).*(ухвалив|підписав|відкрили|запровадили|загинули|пошкоджено|отримала|повідомило|затвердив|завершили|збудували|відновили|знищили|засіяли|передали|збільшив|зменшив|розпочали|призначив|затримали|запустили|евакуювали).*")))
      chosen=t;
    if(chosen.isEmpty()&&suitableForestNews(t))chosen=t;
    if(chosen.isEmpty())return "";
    chosen=chosen.replaceAll("(?iu)\\s*[-—|]\\s*(ТСН|Укрінформ|новини України).*$","").trim();
    if(chosen.length()>185)return "";
    if(chosen.endsWith("."))chosen=chosen.substring(0,chosen.length()-1);
    return chosen;
  }
  private ArrayList<String> readFacts(String xml) throws Exception{
    XmlPullParser p=XmlPullParserFactory.newInstance().newPullParser();
    p.setInput(new StringReader(xml));
    ArrayList<String> facts=new ArrayList<>();
    boolean inItem=false;String title="",description="";
    int event=p.getEventType();
    while(event!=XmlPullParser.END_DOCUMENT&&facts.size()<18){
      if(event==XmlPullParser.START_TAG){
        String tag=p.getName();
        if("item".equalsIgnoreCase(tag)||"entry".equalsIgnoreCase(tag)){
          inItem=true;title="";description="";
        }else if(inItem&&"title".equalsIgnoreCase(tag))title=p.nextText();
        else if(inItem&&("description".equalsIgnoreCase(tag)||"summary".equalsIgnoreCase(tag)))description=p.nextText();
      }else if(event==XmlPullParser.END_TAG&&inItem&&
          ("item".equalsIgnoreCase(p.getName())||"entry".equalsIgnoreCase(p.getName()))){
        inItem=false;String fact=factText(title,description);
        if(!fact.isEmpty()&&!facts.contains(fact))facts.add(fact);
      }
      event=p.next();
    }
    return facts;
  }
  // Оцінки, політичні коментарі й клікбейт не потрапляють до інформаційної стрічки.
  // Заголовки цього сайту часто короткі: не застосовуємо старий фільтр ТСН.
  // На сторінці «Новини» не вимагаємо ключового слова в кожному заголовку:
  // інакше відкидаються корисні повідомлення про лісову галузь.
  // Без тематичних, мовних і стилістичних фільтрів заголовків.
  // Відкидаємо лише порожній текст та надто довгі технічні рядки.
  private boolean suitableForestNews(String text){
    if(text==null)return false;
    String title=text.replaceAll("\\s+"," ").trim();
    if(title.isEmpty()||title.length()>350)return false;
    return isUkrainianTitle(title);
  }
  // Без сервісу перекладу: не допускаємо російськомовні та невизначені заголовки.
  // Це консервативний евристичний фільтр мови, а не перекладач.
  private boolean isUkrainianTitle(String title){
    String s=" "+title.toLowerCase(new Locale("uk","UA"))
      .replaceAll("[^\\p{L}]+"," ").trim()+" ";
    if(s.matches(".*[ыэъё].*"))return false;
    String[] russian={" что "," это "," для этого "," который "," которая ",
      " которые "," также "," сегодня "," сейчас "," после "," будет ",
      " были "," года "," леса "," лесов "," древесины "," украины ",
      " россии "," российские "," заявил "," сообщили "," власти ",
      " предприятие "," предприятий "," производство "," согласно ",
      " более "," около "," между "," области "," новый "," новые ",
      " новые "," строительство "," незаконной "," рубки "," в украине ",
      " из за "," из "," по данным "," лесной "," лесные "," деревьев "};
    for(String word:russian)if(s.contains(word))return false;
    // Українські літери — позитивне підтвердження, без них мову не вгадуємо.
    if(s.matches(".*[іїєґ].*"))return true;
    String[] ukrainian={" та "," для "," від "," щодо "," через ",
      " понад "," серед "," під "," над "," після "," сталося ",
      " ухвалили "," лісів "," лісу "," лісові "," лісове ",
      " деревини "," деревину "," громаді "," громад "," заготівлю ",
      " України "," українськ "," області "," року "," роки ",
      " у "," на "," в "," з "," до "," про "};
    // Однієї спільної службової частки замало для визначення мови.
    int distinct=0;
    for(String word:ukrainian){
      if(word.equals(" у ")||word.equals(" на ")||word.equals(" в ")||
         word.equals(" з ")||word.equals(" до ")||word.equals(" про "))continue;
      if(s.contains(word.toLowerCase(new Locale("uk","UA"))))distinct++;
    }
    return distinct>=2;
  }
  // Заголовки сторінок, а також посилання на публікації в блоках, де немає h3.
  // Не додаємо скорочені заголовки з карток сайту.
  private boolean completeNewsTitle(String text){
    if(text==null)return false;
    String t=text.trim();
    return !t.endsWith("...")&&!t.endsWith("…");
  }
  // WordPress REST API повертає лише записи типу post, а не меню чи кнопки.
  private ArrayList<ScreenNews> readForestPosts(String json) throws Exception{
    JSONArray posts=new JSONArray(json);
    ArrayList<ScreenNews> result=new ArrayList<>();
    for(int i=0;i<posts.length()&&result.size()<40;i++){
      JSONObject post=posts.optJSONObject(i);
      if(post==null||!"publish".equals(post.optString("status","publish")))continue;
      JSONObject title=post.optJSONObject("title");if(title==null)continue;
      String heading=plain(title.optString("rendered", ""));
      String date=post.optString("date_gmt","");
      if(!date.isEmpty()&&!date.equals("null"))date+="Z";else date=post.optString("date","");
      if(completeNewsTitle(heading)&&suitableForestNews(heading))result.add(new ScreenNews(heading,heading,"","","",date));
    }
    return result;
  }
  private ArrayList<ScreenNews> readForestFeed(String xml) throws Exception{
    XmlPullParser p=XmlPullParserFactory.newInstance().newPullParser();
    p.setInput(new StringReader(xml));
    ArrayList<ScreenNews> result=new ArrayList<>();
    boolean inItem=false;String title="",date="";
    int event=p.getEventType();
    while(event!=XmlPullParser.END_DOCUMENT&&result.size()<40){
      if(event==XmlPullParser.START_TAG){
        String tag=p.getName();
        if("item".equalsIgnoreCase(tag)||"entry".equalsIgnoreCase(tag)){
          inItem=true;title="";date="";
        }else if(inItem&&"title".equalsIgnoreCase(tag))title=p.nextText();
        else if(inItem&&("pubDate".equalsIgnoreCase(tag)||"published".equalsIgnoreCase(tag)||"dc:date".equalsIgnoreCase(tag)))date=p.nextText();
      }else if(event==XmlPullParser.END_TAG&&inItem&&
          ("item".equalsIgnoreCase(p.getName())||"entry".equalsIgnoreCase(p.getName()))){
        inItem=false;String heading=plain(title).replaceAll("\\s+"," ").trim();
        if(completeNewsTitle(heading)&&suitableForestNews(heading))result.add(new ScreenNews(heading,heading,"","","",date));
      }
      event=p.next();
    }
    return result;
  }
  private static void addTickerNews(Map<String,ScreenNews> target,ScreenNews item){
    ScreenNews old=target.get(item.title);
    if(old==null||(parseNewsDate(old.date)==null&&parseNewsDate(item.date)!=null))target.put(item.title,item);
  }
  private void loadNews(){
    if(tickerNewsLoading)return;tickerNewsLoading=true;
    new Thread(()->{
      LinkedHashMap<String,ScreenNews> fresh=new LinkedHashMap<>();
      for(String source:NEWS_URLS){
        try{for(ScreenNews item:readForestFeed(fetch(source)))addTickerNews(fresh,item);}catch(Exception ignored){}
      }
      // Keep the existing bounded source fetch, not an unbounded historical archive crawl.
      for(int page=1;page<=4&&fresh.size()<20;page++){
        try{
          ArrayList<ScreenNews> posts=readForestPosts(fetch("https://www.openforest.org.ua/wp-json/wp/v2/posts?per_page=30&page="+page));
          if(posts.isEmpty())break;
          for(ScreenNews item:posts)addTickerNews(fresh,item);
        }catch(Exception ignored){break;}
      }
      runOnUiThread(()->{
        tickerNewsLoading=false;
        if(!fresh.isEmpty()){
          tickerNewsSource.clear();tickerNewsSource.addAll(fresh.values());
          JSONArray cache=new JSONArray();
          for(ScreenNews item:tickerNewsSource)try{
            JSONObject entry=new JSONObject();entry.put("title",item.title);entry.put("date",item.date);cache.put(entry);
          }catch(Exception ignored){}
          getPreferences(0).edit().putInt("news_cache_version",NEWS_CACHE_VERSION).putString("news_dated_cache",cache.toString()).apply();
        }
        applyNewsPeriod();
      });
    }).start();
  }
  private String plain(String s){
    String cleaned=s.replaceAll("(?is)<script[^>]*>.*?</script>"," ").replaceAll("(?is)<style[^>]*>.*?</style>"," ");
    cleaned=cleaned.replaceAll("(?is)<[^>]+>"," ");
    return Html.fromHtml(cleaned,Html.FROM_HTML_MODE_LEGACY).toString().replaceAll("\\s+"," ").trim();
  }
  private boolean excludeHoliday(String value){
    String s=value.toLowerCase(new Locale("uk","UA"));
    return s.contains("іменин")||s.contains("імена сьогодні")||
      s.contains("день ангела")||s.contains("дні ангела")||
      s.contains("ангела сьогодні")||s.contains("хто народився")||
      s.contains("народилися сьогодні")||s.contains("народження знаменитост")||
      s.contains("день народження відомих")||s.contains("дні народження відомих");
  }
  private void loadHolidays(){new Thread(()->{
    try{
      String html=fetch(HOLIDAY_URL);
      // Read only today's dated holiday cards, not navigation or unrelated links.
      // The page also contains other dates, birthdays and general article links.
      LinkedHashSet<String> result=new LinkedHashSet<>();
      String key=todayKey();
      Calendar kyiv=Calendar.getInstance(TimeZone.getTimeZone("Europe/Kyiv"));
      String[] monthNames={"січня","лютого","березня","квітня","травня","червня",
        "липня","серпня","вересня","жовтня","листопада","грудня"};
      String expectedDate=kyiv.get(Calendar.DAY_OF_MONTH)+" "+monthNames[kyiv.get(Calendar.MONTH)];
      int endSection=html.toLowerCase(Locale.ROOT).indexOf("зараз також тривають");
      if(endSection<0)endSection=html.length();
      String section=html.substring(0,endSection);
      Pattern headings=Pattern.compile("(?is)<h3\\b[^>]*>(.*?)</h3>");
      Matcher m=headings.matcher(section);
      ArrayList<String> names=new ArrayList<>();
      ArrayList<Integer> positions=new ArrayList<>();
      while(m.find()){
        names.add(plain(m.group(1)));
        positions.add(m.end());
      }
      for(int i=0;i<names.size()&&result.size()<24;i++){
        String s=names.get(i);
        if(s.length()<8||s.length()>105||excludeHoliday(s))continue;
        int from=positions.get(i);
        int to=i+1<positions.size()?section.lastIndexOf("<h3",positions.get(i+1)):section.length();
        if(to<from)to=section.length();
        String details=plain(section.substring(from,to)).toLowerCase(new Locale("uk","UA"));
        // Require an explicit date inside the card itself.
        if(details.contains(expectedDate))result.add(s);
      }
      if(!result.isEmpty()){
        JSONArray arr=new JSONArray();for(String s:result)arr.put(s);
        getPreferences(0).edit().putInt("holiday_cache_version",HOLIDAY_CACHE_VERSION).putString("holiday_date",key)
          .putString("holiday_cache",arr.toString()).apply();
        runOnUiThread(()->{
          if(!todayKey().equals(key))return;
          holidays.clear();holidays.addAll(result);holidayIndex=0;holidayDate=key;
          updateTopRotation();
        });
      }else if(holidays.isEmpty())runOnUiThread(()->holidaySwitcher.setCurrentText("Інформація про свята недоступна"));
    }catch(Exception ignored){
      if(holidays.isEmpty())runOnUiThread(()->holidaySwitcher.setCurrentText("Інформація про свята недоступна"));
    }
  }).start();}
  private String degrees(double v){return (v>0?"+":"")+Math.round(v);}
  private String symbol(int code){if(code==0)return "☀";if(code<=3)return "⛅";if(code<=48)return "☁";if(code<=67)return "🌧";if(code<=77)return "❄";return "🌦";}
  @Override public void onBackPressed(){if(inManual()){finishManual(true);return;}if(silenceActive)return;if(gameOverlay!=null){closeGames();return;}if(siteOpen){if(web.canGoBack()&&!"about:blank".equals(web.getUrl()))web.goBack();else showVideo();}else requestSettings();}
  @Override protected void onResume(){super.onResume();immersive();activityResumed=true;
    refreshYoutubeMode(false);
    if(!inManual()&&!silenceActive&&!screenNewsShowing&&!birthdayShowing&&gameOverlay==null){updateVisibility();applyAlertAppearance();updateSeasonVisibility();}
    resumeYoutubeIfHome();
    if(!inManual()&&!youtubeReplacesBackground()&&!silenceActive&&!siteOpen&&!birthdayShowing&&gameOverlay==null&&!screenNewsShowing&&video!=null&&!playlist.isEmpty()&&!video.isPlaying())video.start();}
  @Override protected void onPause(){activityResumed=false;stopAlertEditing(false);if(inManual())finishManual(false);syncYoutubePlayback();if(video!=null&&video.isPlaying())video.pause();super.onPause();}
  @Override protected void onDestroy(){stopAlertEditing(false);handler.removeCallbacks(newsPoll);handler.removeCallbacks(closeScreenNews);handler.removeCallbacks(nextNewsPhoto);unregisterUpdateReceiver();dismissUpdateProgress();handler.removeCallbacksAndMessages(null);
    activityResumed=false;endSilence();stopYoutube();handler.removeCallbacks(gameIdle);handler.removeCallbacks(tickerFrame);if(tickerText!=null)tickerText.clearAnimation();if(web!=null)web.destroy();if(alertWeb!=null)alertWeb.destroy();stopBirthdayMusic();stopGameSound();super.onDestroy();}
  // Зовнішня папка залишається для фото ювілярів, хвилини мовчання та резервного читання старих ресурсів.
  private Uri gameFile(String... parts){
    if(dataFolder==null)return null;
    try{
      String parent=DocumentsContract.getTreeDocumentId(dataFolder);
      for(String part:parts){
        Uri list=DocumentsContract.buildChildDocumentsUriUsingTree(dataFolder,parent);
        String found=null;
        try(Cursor c=getContentResolver().query(list,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
          if(c!=null)while(c.moveToNext())if(part.equalsIgnoreCase(c.getString(1))){found=c.getString(0);break;}
        }
        if(found==null)return null;
        parent=found;
      }
      return DocumentsContract.buildDocumentUriUsingTree(dataFolder,parent);
    }catch(Exception ignored){return null;}
  }
  private Bitmap bundledBitmap(String path){
    try(InputStream in=getAssets().open(path)){return BitmapFactory.decodeStream(in);}
    catch(Exception ignored){return null;}
  }
  private ImageView gameImage(String... path){
    ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
    String asset=TextUtils.join("/",path);
    boolean isBackground="Games/background.png".equals(asset);
    Bitmap bitmap=isBackground?gameBackgroundBitmap:null;
    if(bitmap==null)bitmap=bundledBitmap(asset);
    if(bitmap==null){
      Uri uri=gameFile(path);
      if(uri!=null)try(InputStream in=getContentResolver().openInputStream(uri)){
        if(in!=null)bitmap=BitmapFactory.decodeStream(in);
      }catch(Exception ignored){}
    }
    if(isBackground)gameBackgroundBitmap=bitmap;
    if(bitmap!=null)iv.setImageBitmap(bitmap);
    return iv;
  }
  private final String[] treeNames={"дуб","клен","сосна","ялина","каштан","береза","вільха","туя","ялівець"};
  private final String[] treeLabels={"Дуб звичайний","Клен звичайний","Сосна звичайна","Ялина звичайна","Каштан звичайний","Береза повисла","Вільха чорна","Туя західна","Ялівець звичайний"};
  private final String[] animalNames={"вовк","лисиця","лось","олень","косуля","глухар","яструб","курка","собака","кіт","корова","свиня","коза","індик"};
  private final String[] mushroomNames={"маслюк","білий гриб","лисичка","сироїжки","підберезовик","печериці","бліда поганка","мухомор червоний","мухомор зелений","несправжній опеньок","павутинник","печериця темно-луската"};
  private boolean gameCorrect(String item){
    if(gameMode==0)return true;
    String[] names=gameMode==1?animalNames:mushroomNames;
    int i=Arrays.asList(names).indexOf(item);
    return i>=0&&i<(gameMode==1?7:6);
  }
  private TextView gameText(String text,int size,int color){
    TextView v=label(text,size,true);v.setTextColor(color);v.setGravity(Gravity.CENTER);
    v.setShadowLayer(3,1,2,Color.BLACK);return v;
  }
  private TextView gameButton(String text,int color){
    TextView v=gameText(text,21,Color.WHITE);v.setPadding(dp(16),dp(12),dp(16),dp(12));v.setBackground(bg(color,16));return v;
  }
  private void gameResetIdle(){gameLastTouch=System.currentTimeMillis();handler.removeCallbacks(gameIdle);handler.post(gameIdle);}
  private void gameShell(){
    if(gameOverlay!=null)root.removeView(gameOverlay);
    gameOverlay=new FrameLayout(this);root.addView(gameOverlay,new FrameLayout.LayoutParams(-1,-1));
    applyAlertAppearance(); // Карта прихована в меню ігор та під час гри.
    updateSeasonVisibility();
    gameOverlay.setBackgroundColor(0xFF21452B);
    ImageView bg=gameImage("Games","background.png");bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
    gameOverlay.addView(bg,new FrameLayout.LayoutParams(-1,-1));
    if(topPanel!=null){topPanel.setVisibility(View.VISIBLE);topPanel.bringToFront();}
    // Таймер бездіяльності працює приховано: не додаємо лічильник на екран.
    gameTimerLabel=null;
    gameResetIdle();
  }
  private void closeGames(){
    handler.removeCallbacks(gameIdle);stopGameSound();
    if(gameOverlay!=null){root.removeView(gameOverlay);gameOverlay=null;}
    applyAlertAppearance(); // Після виходу повертаємо карту лише до відео.
    updateSeasonVisibility();
    gameMode=-1;gameTimerLabel=null;gameFinished=false;gameBusy=false;differenceLevels=null;
    if(topPanel!=null)topPanel.setVisibility(View.VISIBLE);
    resumeYoutubeIfHome();
    if(!youtubeReplacesBackground()&&!siteOpen&&!screenNewsShowing&&!birthdayShowing&&!silenceActive&&video!=null&&!playlist.isEmpty())video.start();
  }
  private void gameExitButton(){
    TextView exit=gameButton("Завершити гру",0xDDAC2929);
    FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(-2,dp(52),Gravity.RIGHT|Gravity.BOTTOM);
    ep.setMargins(0,0,dp(14),dp(12));gameOverlay.addView(exit,ep);
    exit.setOnClickListener(v->closeGames());
  }
  private void openGameMenu(){
    // All four games can open even when the external MalinForest folder is not selected.
    if(inManual()||silenceActive||siteOpen||birthdayShowing||!gamesAvailable())return;
    if(video!=null&&video.isPlaying())video.pause();
    gameMode=-1;gameShell();syncYoutubePlayback();
    TextView title=gameText("ІНТЕРАКТИВНІ ІГРИ",32,Color.WHITE);
    FrameLayout.LayoutParams ttl=new FrameLayout.LayoutParams(-1,dp(65),Gravity.TOP);
    ttl.topMargin=dp(70);gameOverlay.addView(title,ttl);
    LinearLayout cards=new LinearLayout(this);cards.setGravity(Gravity.CENTER);cards.setPadding(dp(20),dp(8),dp(20),dp(8));
    FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-1);cp.topMargin=dp(145);cp.bottomMargin=dp(90);
    gameOverlay.addView(cards,cp);
    String[][] images={{"Games","DeYaRostu","Дерева","дуб.jpg"},{"Games","DeYaZhyvu","Тварини","лисиця.jpg"},{"Games","Gruby","Гриби","білий гриб.jpg"},{"Games","Differences","pair-1.webp"}};
    int visible=enabledGameCount();
    int width=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
    int cardWidth=Math.min(dp(350),Math.max(1,(width-dp(40)-dp(16)*visible)/Math.max(1,visible)));
    for(int i=0;i<GAME_NAMES.length;i++){
      if(!gameEnabled(i))continue;
      final int mode=i;
      LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(8),dp(8),dp(8),dp(8));
      card.setBackground(bg(0xEAE5F3DC,18));
      LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(cardWidth,-1);p.setMargins(dp(8),0,dp(8),0);cards.addView(card,p);
      ImageView image=gameImage(images[i]);card.addView(image,new LinearLayout.LayoutParams(-1,0,1));
      TextView text=gameText(GAME_NAMES[i],22,0xFF173F28);text.setShadowLayer(0,0,0,0);text.setMaxLines(2);
      if(Build.VERSION.SDK_INT>=26)text.setAutoSizeTextTypeUniformWithConfiguration(12,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
      card.addView(text,new LinearLayout.LayoutParams(-1,dp(66)));
      card.setOnClickListener(v->startGame(mode));
    }
    gameExitButton();
  }
  private void startGame(int mode){
    if(inManual()||silenceActive||!enabled("games")||!gameEnabled(mode))return;
    gameMode=mode;gameLives=3;gameIndex=0;gameFinished=false;gameBusy=false;
    gameQueue.clear();remainingTrees.clear();differenceLevels=null;
    if(mode==DIFFERENCES_MODE){
      try{differenceLevels=DifferenceGameView.readLevels(this);}
      catch(Exception e){Toast.makeText(this,"Не вдалося відкрити завдання гри",Toast.LENGTH_LONG).show();openGameMenu();return;}
      showDifferenceRound();return;
    }
    if(mode==0){gameQueue.addAll(Arrays.asList(treeNames));remainingTrees.addAll(Arrays.asList(treeNames));Collections.shuffle(remainingTrees,gameRandom);}
    else if(mode==1)gameQueue.addAll(Arrays.asList(animalNames));
    else gameQueue.addAll(Arrays.asList(mushroomNames));
    Collections.shuffle(gameQueue,gameRandom);
    showGameRound();
  }
  private void showGameRound(){
    if(gameMode<0)return;
    if(gameMode==DIFFERENCES_MODE){showDifferenceRound();return;}
    if(gameIndex>=gameQueue.size()||gameLives<=0){showGameEnd();return;}
    gameBusy=false;gameShell();
    TextView title=gameText(GAME_NAMES[gameMode],30,Color.WHITE);
    FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,dp(50),Gravity.TOP);tp.topMargin=dp(14);tp.leftMargin=dp(125);tp.rightMargin=dp(145);
    gameOverlay.addView(title,tp);
    StringBuilder heartsText=new StringBuilder();for(int k=0;k<gameLives;k++)heartsText.append("❤ ");for(int k=gameLives;k<3;k++)heartsText.append("♡ ");
    TextView hearts=gameText(heartsText.toString(),27,0xFFFF4444);
    FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(dp(150),dp(50),Gravity.RIGHT|Gravity.TOP);hp.topMargin=dp(10);gameOverlay.addView(hearts,hp);
    String item=gameQueue.get(gameIndex);
    LinearLayout question=new LinearLayout(this);question.setOrientation(LinearLayout.VERTICAL);question.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams qp=new FrameLayout.LayoutParams(-1,-1);qp.topMargin=dp(72);qp.bottomMargin=dp(gameMode==0?165:125);
    gameOverlay.addView(question,qp);
    ImageView photo=gameMode==0?gameImage("Games","DeYaRostu","Плоди",item+".jpg"):
      gameMode==1?gameImage("Games","DeYaZhyvu","Тварини",item+".jpg"):
      gameImage("Games","Gruby","Гриби",item+".jpg");
    photo.setBackground(bg(0xCFFFFFFF,14));
    question.addView(photo,new LinearLayout.LayoutParams(-1,0,1));
    if(gameMode!=0){TextView caption=gameText(item.substring(0,1).toUpperCase(new Locale("uk"))+item.substring(1),24,Color.WHITE);
      question.addView(caption,new LinearLayout.LayoutParams(-1,dp(46)));}
    photo.setTranslationY(-dp(110));photo.setAlpha(0f);photo.animate().translationY(0).alpha(1).setDuration(550).start();
    TextView feedback=gameText("",25,Color.WHITE);
    FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-1,dp(52),Gravity.BOTTOM);fp.bottomMargin=dp(gameMode==0?122:85);
    gameOverlay.addView(feedback,fp);
    if(gameMode==0){
      // Усі дерева завжди в одному рядку: ширина ділиться порівну без прокручування.
      LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);
      FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(-1,dp(122),Gravity.BOTTOM);
      sp.bottomMargin=dp(12);sp.leftMargin=dp(6);sp.rightMargin=dp(165);
      gameOverlay.addView(row,sp);
      for(String tree:remainingTrees){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(bg(0xDDEAF1DE,10));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(118),1f);
        bp.setMargins(dp(2),0,dp(2),0);row.addView(card,bp);
        ImageView img=gameImage("Games","DeYaRostu","Дерева",tree+".jpg");
        card.addView(img,new LinearLayout.LayoutParams(-1,0,1));
        int idx=Arrays.asList(treeNames).indexOf(tree);
        TextView lbl=gameText(idx>=0?treeLabels[idx]:tree,10,0xFF173D29);
        lbl.setShadowLayer(0,0,0,0);lbl.setMaxLines(2);lbl.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(lbl,new LinearLayout.LayoutParams(-1,dp(36)));
        card.setOnClickListener(v->gameAnswer(tree.equals(item),tree,feedback));
      }
    }else{
      LinearLayout choices=new LinearLayout(this);choices.setGravity(Gravity.CENTER);
      FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,dp(75),Gravity.BOTTOM);bp.bottomMargin=dp(12);bp.rightMargin=dp(165);bp.leftMargin=dp(20);
      gameOverlay.addView(choices,bp);
      String[] labels=gameMode==1?new String[]{"ДИКИЙ\n(в лісі)","СВІЙСЬКИЙ\n(в домашніх умовах)"}:new String[]{"ЇСТІВНИЙ","НЕЇСТІВНИЙ"};
      for(int i=0;i<2;i++){
        final boolean pickedFirst=i==0;
        TextView btn=gameButton(labels[i],i==0?0xE322733D:0xDDA74B30);
        if(gameMode==1){btn.setSingleLine(false);btn.setMaxLines(2);btn.setTextSize(18);btn.setGravity(Gravity.CENTER);}
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(65),1);cp.setMargins(dp(8),0,dp(8),0);choices.addView(btn,cp);
        btn.setOnClickListener(v->gameAnswer(pickedFirst==gameCorrect(item),item,feedback));
      }
    }
    gameExitButton();
  }
  private void gameAnswer(boolean correct,String item,TextView feedback){
    if(gameBusy||gameFinished)return;
    gameBusy=true;playGameSound(correct);
    final FrameLayout answerOverlay=gameOverlay;final int answerMode=gameMode;
    if(correct){
      feedback.setText("Вірно! 🎉");feedback.setTextColor(0xFFB8FF92);
      for(int i=0;i<15;i++){
        TextView conf=gameText(i%2==0?"✦":"●",20,i%3==0?0xFFFFDA42:0xFF92F3FF);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(30),dp(30),Gravity.TOP|Gravity.LEFT);
        int x=gameRandom.nextInt(Math.max(1,getResources().getDisplayMetrics().widthPixels-dp(30)));
        p.leftMargin=x;p.topMargin=dp(80)+gameRandom.nextInt(dp(130));gameOverlay.addView(conf,p);
        conf.animate().translationY(dp(170)+gameRandom.nextInt(dp(100))).rotation(gameRandom.nextInt(360)).alpha(0f).setDuration(1000).start();
      }
      if(gameMode==0)remainingTrees.remove(item);
      gameIndex++;
      handler.postDelayed(()->{if(gameOverlay==answerOverlay&&gameMode==answerMode)showGameRound();},1250);
    }else{
      gameLives--;feedback.setText("Невірно, спробуй ще раз");feedback.setTextColor(0xFFFFE7A8);
      if(gameLives==0)handler.postDelayed(()->{if(gameOverlay==answerOverlay&&gameMode==answerMode)showGameEnd();},1200);
      else handler.postDelayed(()->{if(gameOverlay==answerOverlay&&gameMode==answerMode)showGameRound();},950);
    }
  }
  private void showGameEnd(){
    gameFinished=true;gameShell();
    String endMessage=gameMode==DIFFERENCES_MODE?"Вітаємо! Знайдено всі 25 відмінностей!":gameLives==0?"Гру завершено":"Молодець! Усі відповіді правильні!";
    TextView msg=gameText(endMessage,30,Color.WHITE);
    FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-1,dp(95),Gravity.CENTER);gameOverlay.addView(msg,mp);
    LinearLayout buttons=new LinearLayout(this);buttons.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,dp(80),Gravity.BOTTOM);bp.bottomMargin=dp(65);gameOverlay.addView(buttons,bp);
    TextView retry=gameButton("Спробувати ще раз",0xE327743B);
    LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-2,dp(62));rp.setMargins(dp(10),0,dp(10),0);buttons.addView(retry,rp);
    retry.setOnClickListener(v->startGame(gameMode));
    gameExitButton();
  }
  private void showDifferenceRound(){
    if(gameMode!=DIFFERENCES_MODE||differenceLevels==null)return;
    if(gameIndex>=differenceLevels.size()){showGameEnd();return;}
    gameBusy=false;gameFinished=false;gameShell();
    final FrameLayout round=gameOverlay;
    final int roundIndex=gameIndex;
    final DifferenceGameView.Level level=differenceLevels.get(roundIndex);
    LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
    body.setGravity(Gravity.CENTER);body.setPadding(dp(12),0,dp(12),0);
    FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,-1);
    bp.topMargin=dp(90);bp.bottomMargin=dp(72);
    round.addView(body,bp);
    LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
    body.addView(heading,new LinearLayout.LayoutParams(-1,dp(46)));
    TextView title=gameText("Завдання "+(roundIndex+1)+"/"+differenceLevels.size()+"  •  "+level.title,22,Color.WHITE);
    title.setMaxLines(2);
    if(Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(12,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    heading.addView(title,new LinearLayout.LayoutParams(0,-1,1));
    TextView score=gameText("Знайдено: 0 / 5",22,0xFFB8FF92);
    heading.addView(score,new LinearLayout.LayoutParams(dp(220),-1));
    TextView feedback=gameText("Натискай на відмінності на будь-якій картинці",17,Color.WHITE);feedback.setMaxLines(2);
    TextView next=gameButton(roundIndex+1==differenceLevels.size()?"Підсумок":"Наступне завдання",0xE327743B);
    next.setEnabled(false);next.setAlpha(.5f);
    int screenWidth=round.getWidth()>0?round.getWidth():getResources().getDisplayMetrics().widthPixels;
    int actionWidth=Math.min(dp(260),Math.max(1,(screenWidth-dp(42))/2));
    if(Build.VERSION.SDK_INT>=26)next.setAutoSizeTextTypeUniformWithConfiguration(11,21,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    next.setMaxLines(2);
    FrameLayout.LayoutParams np=new FrameLayout.LayoutParams(actionWidth,dp(52),Gravity.BOTTOM|Gravity.LEFT);
    np.bottomMargin=dp(12);np.leftMargin=dp(14);
    round.addView(next,np);
    try{
      DifferenceGameView puzzle=new DifferenceGameView(this,level,(result,found,total)->{
        if(gameOverlay!=round||gameMode!=DIFFERENCES_MODE||silenceActive||gameIndex!=roundIndex)return;
        score.setText("Знайдено: "+found+" / "+total);
        if(result==DifferenceGameView.CORRECT){
          playGameSound(true);feedback.setTextColor(0xFFB8FF92);
          feedback.setText(found==total?"Молодець! Усі відмінності знайдено!":"Вірно! Шукай далі.");
          if(found==total){next.setEnabled(true);next.setAlpha(1f);}
        }else if(result==DifferenceGameView.MISS){
          playGameSound(false);feedback.setTextColor(0xFFFFD7B0);feedback.setText("Тут немає відмінності. Спробуй ще!");
        }else{
          feedback.setTextColor(Color.WHITE);feedback.setText("Цю відмінність уже знайдено.");
        }
      });
      body.addView(puzzle,new LinearLayout.LayoutParams(-1,0,1f));
      body.addView(feedback,new LinearLayout.LayoutParams(-1,dp(36)));
    }catch(Exception e){
      Toast.makeText(this,"Не вдалося завантажити картинку гри",Toast.LENGTH_LONG).show();
      openGameMenu();return;
    }
    next.setOnClickListener(v->{if(gameOverlay==round&&gameMode==DIFFERENCES_MODE&&!silenceActive&&gameIndex==roundIndex&&next.isEnabled()){
      gameIndex++;showDifferenceRound();
    }});
    // Keep both bottom actions clear of the pictures and each other, even on a small screen.
    TextView exit=gameButton("Завершити гру",0xDDAC2929);
    if(Build.VERSION.SDK_INT>=26)exit.setAutoSizeTextTypeUniformWithConfiguration(11,21,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    exit.setMaxLines(2);
    FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(actionWidth,dp(52),Gravity.BOTTOM|Gravity.RIGHT);
    ep.bottomMargin=dp(12);ep.rightMargin=dp(14);round.addView(exit,ep);
    exit.setOnClickListener(v->closeGames());
  }

  // Читаємо XLSX як стандартний ZIP/XML без сторонніх залежностей.
  private Uri dataFile(String name){
    if(dataFolder==null)return null;
    try{Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(dataFolder,DocumentsContract.getTreeDocumentId(dataFolder));
      try(Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
        if(c!=null)while(c.moveToNext())if(name.equalsIgnoreCase(c.getString(1)))return DocumentsContract.buildDocumentUriUsingTree(dataFolder,c.getString(0));
      }}catch(Exception ignored){}return null;
  }
  private static String xmlText(Element e,String tag){NodeList nodes=e.getElementsByTagNameNS("*",tag);return nodes.getLength()>0?nodes.item(0).getTextContent():"";}
  private static Document xml(byte[] bytes)throws Exception{
    if(bytes==null)throw new IOException("Відсутній XML-файл у XLSX");
    // Android XML parsers may not support Apache-specific setFeature flags.
    // XLSX XML does not require DTD; reject DTD/entity declarations explicitly.
    String header=new String(bytes,java.nio.charset.StandardCharsets.UTF_8).toUpperCase(java.util.Locale.ROOT);
    if(header.contains("<!DOCTYPE")||header.contains("<!ENTITY"))throw new IOException("Неприпустимий DTD у XLSX");
    DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);
    return f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));}
  private LinkedHashMap<String,ArrayList<String[]>> readWorkbook(Uri uri)throws Exception{
    HashMap<String,byte[]> files=new HashMap<>();
    try(ZipInputStream z=new ZipInputStream(getContentResolver().openInputStream(uri))){ZipEntry e;ByteArrayOutputStream out;
      while((e=z.getNextEntry())!=null){if(e.getSize()>8*1024*1024)throw new IOException("Завеликий файл");out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=z.read(b))>0){out.write(b,0,n);if(out.size()>8*1024*1024)throw new IOException("Завеликий файл");}files.put(e.getName(),out.toByteArray());}}
    ArrayList<String> shared=new ArrayList<>();
    if(files.containsKey("xl/sharedStrings.xml")){NodeList si=xml(files.get("xl/sharedStrings.xml")).getElementsByTagNameNS("*","si");
      for(int i=0;i<si.getLength();i++)shared.add(si.item(i).getTextContent());}
    Document wb=xml(files.get("xl/workbook.xml"));
    Document rel=xml(files.get("xl/_rels/workbook.xml.rels"));HashMap<String,String> paths=new HashMap<>();
    NodeList rs=rel.getElementsByTagNameNS("*","Relationship");for(int i=0;i<rs.getLength();i++){Element e=(Element)rs.item(i);String path=e.getAttribute("Target");if(path.startsWith("/"))path=path.substring(1);else if(!path.startsWith("xl/"))path="xl/"+path;paths.put(e.getAttribute("Id"),path);}
    LinkedHashMap<String,ArrayList<String[]>> result=new LinkedHashMap<>();
    NodeList sheets=wb.getElementsByTagNameNS("*","sheet");for(int i=0;i<sheets.getLength();i++){
      Element sh=(Element)sheets.item(i);String name=sh.getAttribute("name");String id=sh.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships","id");
      byte[] sheetBytes=files.get(paths.get(id));if(sheetBytes==null)continue;
      NodeList rows=xml(sheetBytes).getElementsByTagNameNS("*","row");ArrayList<String[]> table=new ArrayList<>();
      for(int r=0;r<rows.getLength();r++){String[] cols=new String[8];Arrays.fill(cols,"");NodeList cells=((Element)rows.item(r)).getElementsByTagNameNS("*","c");
        for(int k=0;k<cells.getLength();k++){Element cell=(Element)cells.item(k);String ref=cell.getAttribute("r");int col=0;while(col<ref.length()&&Character.isLetter(ref.charAt(col)))col++;int idx=0;for(int j=0;j<col;j++)idx=idx*26+(Character.toUpperCase(ref.charAt(j))-'A'+1);idx--;
          if(idx<0||idx>=cols.length)continue;String value=xmlText(cell,"v");String type=cell.getAttribute("t");if("s".equals(type)){try{value=shared.get(Integer.parseInt(value));}catch(Exception ignored){value="";}}
          if("inlineStr".equals(type))value=xmlText(cell,"is");cols[idx]=value.trim();}
        table.add(cols);
      }result.put(name,table);
    }return result;
  }
  private void loadData(){if(dataFolder==null)return;new Thread(()->{
    LinkedHashMap<String,ArrayList<String>> newFacts=new LinkedHashMap<>();ArrayList<Person> newPeople=new ArrayList<>();
    String errors="";
    try{Uri f=dataFile("MalinForest.xlsx");if(f!=null){LinkedHashMap<String,ArrayList<String[]>> wb=readWorkbook(f);
      for(Map.Entry<String,ArrayList<String[]>> sh:wb.entrySet()){
        if("Налаштування".equalsIgnoreCase(sh.getKey()))continue;ArrayList<String> messages=new ArrayList<>();
        for(int i=1;i<sh.getValue().size();i++){String[] row=sh.getValue().get(i);if(!row[1].isEmpty()&&!"Ні".equalsIgnoreCase(row[2]))messages.add(row[1]);}
        newFacts.put(sh.getKey(),messages);
      }}else errors+="Немає MalinForest.xlsx. ";}catch(Exception ex){errors+="Помилка MalinForest.xlsx: "+ex.getMessage()+". ";}
    try{Uri f=dataFile("Іменинники.xlsx");if(f==null)f=dataFile("MalinForest_Іменинники.xlsx");if(f!=null){LinkedHashMap<String,ArrayList<String[]>> wb=readWorkbook(f);
      for(String[] row:wb.values().iterator().next()){
        String name=(row[0]+" "+row[1]+" "+row[2]).trim();if(name.isEmpty()||row[0].equalsIgnoreCase("Прізвище"))continue;
        int[] d=parseBirthday(row[5]);if(d!=null)newPeople.add(new Person(name,row[0],row[3],row[4],d[0],d[1],d[2]));
      }}else errors+="Немає Іменинники.xlsx. ";}catch(Exception ex){errors+="Помилка Іменинники.xlsx: "+ex.getMessage();}
    String finalErrors=errors;runOnUiThread(()->{facts.clear();facts.putAll(newFacts);people.clear();people.addAll(newPeople);
      factOrders.clear();
      for(String key:facts.keySet())factPositions.put(key,getPreferences(0).getInt("ticker_pos_"+key,0));
      updateVisibility();if(!finalErrors.isEmpty())Toast.makeText(this,finalErrors,Toast.LENGTH_LONG).show();});
  }).start();}
  private int[] parseBirthday(String raw){try{
    String v=raw.trim();if(v.matches("[0-9]+(\\.[0-9]+)?")){long days=(long)Double.parseDouble(v);Calendar c=Calendar.getInstance();c.set(1899,11,30,12,0);c.add(Calendar.DAY_OF_YEAR,(int)days);return new int[]{c.get(Calendar.DAY_OF_MONTH),c.get(Calendar.MONTH)+1,c.get(Calendar.YEAR)};}
    String[] p=v.split("[./-]");if(p.length==3){int d=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]),y=Integer.parseInt(p[2]);if(y<100)y+=2000; if(d>=1&&d<=31&&m>=1&&m<=12)return new int[]{d,m,y};}
  }catch(Exception ignored){}return null;}
  private String birthdayTimes(){return getPreferences(0).getString("birthday_times","08:45,08:50,08:55");}
  private ArrayList<String> parseTimes(String csv){
    TreeSet<String> sorted=new TreeSet<>();
    for(String part:csv.split(",")){String t=part.trim();if(t.matches("(?:[01]\\d|2[0-3]):[0-5]\\d"))sorted.add(t);}
    return new ArrayList<>(sorted);
  }
  private int birthdayDisplaySeconds(){
    int v=getPreferences(0).getInt("birthday_display_seconds",60);
    return v>=10&&v<=120&&v%10==0?v:60;
  }
  private HashSet<String> disabledBirthdayTimes(){
    return new HashSet<>(parseTimes(getPreferences(0).getString("birthday_disabled_times","")));
  }
  private void birthdaySettings(){
    LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(18),dp(8),dp(18),dp(12));
    ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);
    LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(list);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    TextView heading=label("Тривалість одного привітання",16,true);layout.addView(heading);
    TextView duration=label("",16,false);duration.setGravity(Gravity.CENTER);layout.addView(duration);
    SeekBar seek=new SeekBar(glassContext());seek.setMax(11);seek.setProgress(birthdayDisplaySeconds()/10-1);
    layout.addView(seek);duration.setText(birthdayDurationLabel((seek.getProgress()+1)*10));
    seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar b,int progress,boolean fromUser){duration.setText(birthdayDurationLabel((progress+1)*10));
        if(fromUser)getPreferences(0).edit().putInt("birthday_display_seconds",(progress+1)*10).apply();}
      public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
    });
    TextView add=label("+",40,true);add.setTextColor(GLASS_ACCENT);add.setGravity(Gravity.CENTER);
    layout.addView(add,new LinearLayout.LayoutParams(-1,dp(65)));
    AlertDialog dialog=new GlassBuilder().setTitle("Розклад привітань")
      .setView(layout).setNegativeButton("Закрити",null).create();
    Runnable refreshList=new Runnable(){@Override public void run(){
      list.removeAllViews();HashSet<String> disabled=disabledBirthdayTimes();
      for(String time:parseTimes(birthdayTimes())){
        LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView clock=label(time,29,true);clock.setTextColor(GLASS_TEXT);clock.setPadding(dp(8),dp(10),dp(8),dp(10));
        row.addView(clock,new LinearLayout.LayoutParams(0,dp(70),1));
        clock.setOnClickListener(v->birthdayTimePicker(time,()->{dialog.dismiss();birthdaySettings();}));
        Switch toggle=new Switch(glassContext());toggle.setChecked(!disabled.contains(time));styleGlassSwitch(toggle);
        toggle.setContentDescription("Увімкнути привітання о "+time);
        row.addView(toggle);toggle.setOnCheckedChangeListener((button,checked)->{
          HashSet<String> d=disabledBirthdayTimes();if(checked)d.remove(time);else d.add(time);
          getPreferences(0).edit().putString("birthday_disabled_times",TextUtils.join(",",d)).apply();
        });
        TextView remove=label("✕",23,true);remove.setGravity(Gravity.CENTER);
        remove.setContentDescription("Видалити "+time);remove.setPadding(dp(14),0,dp(6),0);
        row.addView(remove);remove.setOnClickListener(v->{
          ArrayList<String> times=parseTimes(birthdayTimes());times.remove(time);
          HashSet<String> d=disabledBirthdayTimes();d.remove(time);
          getPreferences(0).edit().putString("birthday_times",TextUtils.join(",",times))
            .putString("birthday_disabled_times",TextUtils.join(",",d)).apply();run();
        });
        list.addView(row);View line=new View(MainActivity.this);line.setBackgroundColor(0x30FFFFFF);
        list.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
      }
    }};
    refreshList.run();
    add.setOnClickListener(v->birthdayTimePicker(null,()->{dialog.dismiss();birthdaySettings();}));
    showGlass(dialog,false);
  }
  private String birthdayDurationLabel(int seconds){
    return seconds<60?seconds+" сек":seconds%60==0?(seconds/60)+" хв":(seconds/60)+" хв "+(seconds%60)+" сек";
  }
  private void birthdayTimePicker(String oldTime,Runnable onSaved){
    LinearLayout wrapper=new LinearLayout(this);wrapper.setOrientation(LinearLayout.VERTICAL);
    wrapper.setPadding(dp(18),dp(8),dp(18),dp(8));
    TextView label=label("Години                         Хвилини",15,false);
    label.setGravity(Gravity.CENTER);wrapper.addView(label);
    LinearLayout wheels=new LinearLayout(this);wheels.setGravity(Gravity.CENTER);
    NumberPicker hours=new NumberPicker(glassContext()),minutes=new NumberPicker(glassContext());
    hours.setMinValue(0);hours.setMaxValue(23);hours.setFormatter(v->String.format(Locale.US,"%02d",v));
    minutes.setMinValue(0);minutes.setMaxValue(59);minutes.setFormatter(v->String.format(Locale.US,"%02d",v));
    hours.setWrapSelectorWheel(true);minutes.setWrapSelectorWheel(true);
    String initial=oldTime==null?"09:15":oldTime;
    hours.setValue(Integer.parseInt(initial.substring(0,2)));
    minutes.setValue(Integer.parseInt(initial.substring(3,5)));
    wheels.addView(hours,new LinearLayout.LayoutParams(dp(105),dp(190)));
    TextView colon=label(":",28,true);colon.setGravity(Gravity.CENTER);wheels.addView(colon);
    wheels.addView(minutes,new LinearLayout.LayoutParams(dp(105),dp(190)));
    wrapper.addView(wheels);
    new GlassBuilder().setTitle(oldTime==null?"Додати час":"Змінити час")
      .setView(wrapper).setNegativeButton("Скасувати",null).setPositiveButton("Зберегти",(d,w)->{
        String value=String.format(Locale.US,"%02d:%02d",hours.getValue(),minutes.getValue());
        ArrayList<String> times=parseTimes(birthdayTimes());
        if(oldTime!=null)times.remove(oldTime);
        if(times.contains(value)){
          Toast.makeText(this,"Цей час уже є в розкладі",Toast.LENGTH_LONG).show();return;
        }
        times.add(value);Collections.sort(times);
        HashSet<String> disabled=disabledBirthdayTimes();if(oldTime!=null)disabled.remove(oldTime);
        getPreferences(0).edit().putString("birthday_times",TextUtils.join(",",times))
          .putString("birthday_disabled_times",TextUtils.join(",",disabled))
          .putBoolean("birthday_hourly",false).apply();
        onSaved.run();
      }).show();
  }
  private void checkBirthdays(){
    if(inManual()||silenceActive||!enabled("birthdays")||siteOpen||birthdayShowing||dataFolder==null)return;
    Calendar c=Calendar.getInstance();int hour=c.get(Calendar.HOUR_OF_DAY),minute=c.get(Calendar.MINUTE);
    String hhmm=String.format(Locale.US,"%02d:%02d",hour,minute);
    boolean scheduled=parseTimes(birthdayTimes()).contains(hhmm)&&!disabledBirthdayTimes().contains(hhmm);
    if(!scheduled)return;
    String key=todayKey()+"_"+hhmm;
    if(key.equals(lastBirthdaySlot)||getPreferences(0).getBoolean("birthday_shown_"+key,false))return;
    birthdayQueue.clear();birthdayDeferred.clear();
    // On Monday, include both weekend dates; check actual month/year boundaries.
    ArrayList<Calendar> dates=new ArrayList<>();
    Calendar today=(Calendar)c.clone();dates.add(today);
    if(c.get(Calendar.DAY_OF_WEEK)==Calendar.MONDAY){
      Calendar sat=(Calendar)c.clone();sat.add(Calendar.DAY_OF_YEAR,-2);dates.add(sat);
      Calendar sun=(Calendar)c.clone();sun.add(Calendar.DAY_OF_YEAR,-1);dates.add(sun);
    }
    // Do not show Saturday/Sunday cards on weekends; move them to Monday.
    if(c.get(Calendar.DAY_OF_WEEK)==Calendar.SATURDAY||c.get(Calendar.DAY_OF_WEEK)==Calendar.SUNDAY)return;
    for(Calendar date:dates)for(Person p:people)
      if(p.day==date.get(Calendar.DAY_OF_MONTH)&&p.month==date.get(Calendar.MONTH)+1&&isManagement(p)){
        birthdayQueue.add(p);birthdayDeferred.add(!date.equals(today));
      }
    if(birthdayQueue.isEmpty())return;
    lastBirthdaySlot=key;
    getPreferences(0).edit().putBoolean("birthday_shown_"+key,true).apply();
    birthdayQueueIndex=0;showNextBirthday();
  }
  private void stopBirthdayMusic(){
    if(birthdayMusic!=null){try{birthdayMusic.stop();}catch(Exception ignored){}
      try{birthdayMusic.release();}catch(Exception ignored){}birthdayMusic=null;}
  }
  private void startBirthdayMusic(){
    stopBirthdayMusic();
    Uri uri=dataFile("birthday.mp3");if(uri==null)return;
    try{birthdayMusic=new MediaPlayer();birthdayMusic.setDataSource(this,uri);
      birthdayMusic.setLooping(true);
      float volume=getPreferences(0).getInt("birthday_volume",50)/100f;
      birthdayMusic.setVolume(volume,volume);birthdayMusic.prepare();birthdayMusic.start();
    }catch(Exception ex){stopBirthdayMusic();}
  }
  // Photo/<Прізвище>.png: необов'язковий портрет для привітання.
  private String photoKey(String value){
    return java.text.Normalizer.normalize(value==null?"":value.trim(),java.text.Normalizer.Form.NFC).toLowerCase(new Locale("uk","UA"));
  }
  private Uri greetingPhotoUri(Person person){
    if(dataFolder==null)return null;
    String surname=photoKey(person.surname);
    if(surname.isEmpty())return null;
    // Не показуємо чужий портрет, якщо в Excel є різні люди з однаковим прізвищем.
    for(Person other:people){
      if(other!=person&&surname.equals(photoKey(other.surname))&&!photoKey(person.name).equals(photoKey(other.name)))return null;
    }
    try{
      Uri parent=gameFile("Photo");
      if(parent==null)return null;
      Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(dataFolder,DocumentsContract.getDocumentId(parent));
      String expected=surname+".png";
      try(Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
        if(c!=null)while(c.moveToNext()){
          if(expected.equals(photoKey(c.getString(1)))&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2)))
            return DocumentsContract.buildDocumentUriUsingTree(dataFolder,c.getString(0));
        }
      }
    }catch(Exception ignored){}
    return null;
  }
  private Bitmap loadGreetingPhoto(Person person){
    Uri uri=greetingPhotoUri(person);
    if(uri==null)return null;
    try{
      BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
      try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)return null;BitmapFactory.decodeStream(in,null,options);}
      if(options.outWidth<=0||options.outHeight<=0)return null;
      options.inSampleSize=1;
      while(Math.max(options.outWidth,options.outHeight)/(long)options.inSampleSize>1800)options.inSampleSize*=2;
      options.inJustDecodeBounds=false;options.inPreferredConfig=Bitmap.Config.ARGB_8888;
      try(InputStream in=getContentResolver().openInputStream(uri)){return in==null?null:BitmapFactory.decodeStream(in,null,options);}
    }catch(Exception ignored){return null;}
  }
  private void addGreetingPhoto(FrameLayout target,Person person,boolean jubilee,float scale,float left,float top){
    Bitmap bitmap=loadGreetingPhoto(person);
    if(bitmap==null||scale<=0)return;
    // Прив'язка до оригіналу 1536x1024: нижній лівий кут.
    // Ювілейний портрет залишаємо без змін. Для звичайного ДН фото
    // вписується в ліву зону до текстового поля, без обрізання.
    float boxWidth=jubilee?620f:550f,boxHeight=685f;
    float aspect=bitmap.getWidth()/(float)bitmap.getHeight();
    float width=Math.min(boxWidth,boxHeight*aspect);
    float height=jubilee?boxHeight:width/aspect;
    ImageView photo=new ImageView(this);photo.setImageBitmap(bitmap);
    photo.setScaleType(jubilee?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);
    photo.setBackground(null);photo.setContentDescription(null);
    FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(Math.max(1,Math.round(width*scale)),Math.max(1,Math.round(height*scale)),Gravity.TOP|Gravity.LEFT);
    pp.leftMargin=Math.round(left);pp.topMargin=Math.round(top+(1024f-height)*scale);
    target.addView(photo,pp);
  }
  // Підбираємо найбільший шрифт, за якого весь ПІБ поміщається у поле листівки.
  // Вимірюємо сам TextView з фактичним шрифтом і переносами, без обмеження висоти.
  private void fitBirthdayName(TextView name,int width,int height,float maxSizePx){
    name.setMaxLines(Integer.MAX_VALUE);
    name.setEllipsize(null);
    name.setIncludeFontPadding(true);
    int widthSpec=View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY);
    int heightSpec=View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED);
    int lo=1,hi=Math.max(1,(int)Math.floor(maxSizePx)),best=1;
    while(lo<=hi){
      int size=lo+(hi-lo)/2;
      name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);
      name.measure(widthSpec,heightSpec);
      android.text.Layout layout=name.getLayout();
      boolean fits=layout!=null&&layout.getLineCount()<=3&&name.getMeasuredHeight()<=height;
      if(fits){best=size;lo=size+1;}else{hi=size-1;}
    }
    name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,best);
  }
  private void showNextBirthday(){if(youtubeMode()&&silenceActive){handler.postDelayed(nextBirthdayCard,1000);return;}if(siteOpen){stopBirthdayMusic();birthdayShowing=false;applyAlertAppearance();if(birthdayOverlay!=null){root.removeView(birthdayOverlay);birthdayOverlay=null;}updateSeasonVisibility();return;}if(birthdayQueueIndex>=birthdayQueue.size()){
      if(birthdayOverlay!=null){root.removeView(birthdayOverlay);birthdayOverlay=null;}
      stopBirthdayMusic();birthdayShowing=false;applyAlertAppearance();updateSeasonVisibility();resumeYoutubeIfHome();if(!youtubeReplacesBackground()&&!siteOpen&&!screenNewsShowing&&!silenceActive&&gameOverlay==null&&video!=null&&!playlist.isEmpty())video.start();return;}
    birthdayShowing=true;syncYoutubePlayback();applyAlertAppearance();updateSeasonVisibility();if(video!=null&&video.isPlaying())video.pause();
    startBirthdayMusic();
    currentBirthdayDeferred=birthdayDeferred.size()>birthdayQueueIndex&&birthdayDeferred.get(birthdayQueueIndex);
    Person p=birthdayQueue.get(birthdayQueueIndex++);int age=(inManual()?nextBirthdayDate(p).get(Calendar.YEAR):Calendar.getInstance().get(Calendar.YEAR))-p.year;
    boolean jubilee=age>=25&&age%5==0;
    if(birthdayOverlay!=null)root.removeView(birthdayOverlay);
    birthdayOverlay=new FrameLayout(this);birthdayOverlay.setBackgroundColor(Color.BLACK);
    if(inManual())birthdayOverlay.setClickable(true);
    FrameLayout.LayoutParams cardParams=new FrameLayout.LayoutParams(-1,-1);
    if(inManual())cardParams.bottomMargin=dp(64);
    root.addView(birthdayOverlay,cardParams);
    if(topPanel!=null)topPanel.bringToFront();
    Uri img=dataFile(jubilee?"jubilee.png":"birthday.png");
    if(img!=null){try{ImageView view=new ImageView(this);view.setImageURI(img);view.setScaleType(ImageView.ScaleType.FIT_CENTER);
      birthdayOverlay.addView(view,new FrameLayout.LayoutParams(-1,-1));}catch(Exception ignored){}}
    SeasonOverlayView birthdayParticles=new SeasonOverlayView(this);
    birthdayOverlay.addView(birthdayParticles,new FrameLayout.LayoutParams(-1,-1));
    birthdayParticles.setVisibility(getPreferences(0).getBoolean("season_enabled",false)&&!silenceActive?View.VISIBLE:View.GONE);
     // Координати прив'язані до оригінальних PNG 1536x1024 та FIT_CENTER.
     // Підкладок немає: лише текст безпосередньо поверх світлого поля.
     final FrameLayout target=birthdayOverlay;
     target.post(()->{
       if(birthdayOverlay!=target)return;
       int w=target.getWidth(),h=target.getHeight();
       float scale=Math.min(w/1536f,h/1024f);
       float left=(w-1536f*scale)/2f,top=(h-1024f*scale)/2f;
       if(img!=null&&enabled(jubilee?"jubilee_photos":"birthday_photos"))addGreetingPhoto(target,p,jubilee,scale,left,top);
       // Звичайна листівка: світле поле приблизно x=575..1460, y=390..705.
       // Ювілейна: x=390..1450, y=520..810.
       // Звичайна листівка: використовуємо більшу частину світлого поля;
       // для відкладеного привітання залишаємо місце під фактичну дату.
       int x=jubilee?490:590, y=jubilee?(currentBirthdayDeferred?520:535):425;
       int bw=jubilee?860:830, bh=jubilee?(currentBirthdayDeferred?130:148):(currentBirthdayDeferred?160:250);
       TextView name=label(p.name,28,true);
       name.setBackground(null);
       name.setForeground(null);
       name.setTextColor(0xFF51331B);name.setGravity(Gravity.CENTER);
       float base=jubilee?(currentBirthdayDeferred?52:58):62;
       int nameWidth=Math.max(1,Math.round(bw*scale)),nameHeight=Math.max(1,Math.round(bh*scale));
       fitBirthdayName(name,nameWidth,nameHeight,base*scale);
       FrameLayout.LayoutParams np=new FrameLayout.LayoutParams(nameWidth,nameHeight);
       np.leftMargin=Math.round(left+x*scale);np.topMargin=Math.round(top+y*scale);
       target.addView(name,np);
       if(currentBirthdayDeferred){
         String[] months={"січня","лютого","березня","квітня","травня","червня","липня","серпня","вересня","жовтня","листопада","грудня"};
         TextView actualDate=label("День народження — "+p.day+" "+months[p.month-1],20,true);
         actualDate.setBackground(null);actualDate.setForeground(null);actualDate.setTextColor(0xFF755020);
         actualDate.setGravity(Gravity.CENTER);
         actualDate.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,37*scale);
         FrameLayout.LayoutParams dpDate=new FrameLayout.LayoutParams(Math.round(850*scale),Math.round((jubilee?48:68)*scale));
         dpDate.leftMargin=Math.round(left+(jubilee?495:600)*scale);
         dpDate.topMargin=Math.round(top+(jubilee?655:590)*scale);
         target.addView(actualDate,dpDate);
       }
       if(jubilee){
         TextView ageView=label(age+" років",28,true);
         // Вік — тільки текст на оригінальній листівці, без підкладки.
         ageView.setBackground(null);
         ageView.setForeground(null);
         ageView.setIncludeFontPadding(false);
         ageView.setTextColor(0xFF755020);ageView.setGravity(Gravity.CENTER);
         ageView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,55*scale);
         FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(Math.round(700*scale),Math.round(85*scale));
         ap.leftMargin=Math.round(left+570*scale);ap.topMargin=Math.round(top+(currentBirthdayDeferred?705:685)*scale);
         target.addView(ageView,ap);
       }
     });
    if(!inManual())handler.postDelayed(nextBirthdayCard,birthdayDisplaySeconds()*1000L);
  }



}
