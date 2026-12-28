package com.fazzdev.tempmail;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.*;

public class MainActivity extends Activity {
    private final String API = "https://api.mail.tm";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String email = "", password = "", token = "", selectedId = "";
    private TextView address, status, inboxTitle, readerTitle, readerMeta, readerBody;
    private LinearLayout inboxList;
    private Button createButton, refreshButton, copyButton;
    private boolean loading = false;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!token.isEmpty()) loadMessages(false);
            handler.postDelayed(this, 10000);
        }
    };

    private int bg = Color.rgb(9,13,24), panel = Color.rgb(18,27,42),
        panel2 = Color.rgb(25,37,56), line = Color.rgb(43,57,79),
        white = Color.rgb(239,244,255), muted = Color.rgb(145,160,184),
        purple = Color.rgb(111,96,240), green = Color.rgb(40,199,165);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildUi();
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius);
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size);
        t.setTextColor(color); if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w,h); }
    private void pad(View v, int a) { v.setPadding(a,a,a,a); }
    private Button button(String label, int color) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE);
        b.setTextSize(13); b.setAllCaps(false); b.setBackground(shape(color, 28, 0));
        return b;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(bg);
        LinearLayout page = column(); page.setPadding(18,18,18,28); scroll.addView(page);
        setContentView(scroll);

        LinearLayout brand = row(); page.addView(brand, lp(-1,-2));
        TextView logo = text("✉",25,white,true); logo.setGravity(Gravity.CENTER);
        logo.setBackground(shape(purple, 18, 0)); brand.addView(logo, lp(48,48));
        TextView name = text("  TempMail",22,white,true); brand.addView(name);
        TextView badge = text("PRIVATE INBOX",10,muted,true);
        LinearLayout.LayoutParams bp = lp(-2,-2); bp.gravity=Gravity.CENTER_VERTICAL; bp.weight=1; badge.setGravity(Gravity.RIGHT);
        brand.addView(badge,bp);

        TextView headline = text("Email sementara,\nlangsung siap pakai.",29,white,true);
        headline.setPadding(0,30,0,5); page.addView(headline);
        page.addView(text("Buat alamat sekali pakai dan terima pesan.",14,muted,false));

        LinearLayout card = column(); card.setPadding(16,16,16,16);
        card.setBackground(shape(panel,24,line)); LinearLayout.LayoutParams cp=lp(-1,-2); cp.topMargin=22; page.addView(card,cp);
        LinearLayout top = row(); card.addView(top);
        top.addView(text("ALAMAT EMAIL KAMU",12,muted,true), new LinearLayout.LayoutParams(0,-2,1));
        status = text("● Belum dibuat",12,green,true); top.addView(status);
        address = text("Tekan Buat email untuk memulai",16,white,true);
        address.setPadding(14,17,14,17); address.setBackground(shape(bg,14,line));
        LinearLayout.LayoutParams ap=lp(-1,-2); ap.topMargin=14; card.addView(address,ap);
        LinearLayout actions=row(); LinearLayout.LayoutParams acp=lp(-1,-2); acp.topMargin=12; card.addView(actions,acp);
        copyButton=button("Salin",panel2); actions.addView(copyButton,new LinearLayout.LayoutParams(0,52,1));
        createButton=button("✦  Buat email baru",purple); LinearLayout.LayoutParams c1=new LinearLayout.LayoutParams(0,52,1); c1.leftMargin=8; actions.addView(createButton,c1);
        refreshButton=button("↻ Refresh inbox",panel2); refreshButton.setEnabled(false);
        LinearLayout.LayoutParams rp=lp(-1,48); rp.topMargin=9; card.addView(refreshButton,rp);
        TextView note=text("Inbox diperiksa otomatis setiap 10 detik. Jangan gunakan untuk data sensitif.",11,muted,false);
        note.setPadding(2,12,2,0); card.addView(note);

        LinearLayout inboxCard=column(); inboxCard.setBackground(shape(panel,22,line));
        LinearLayout.LayoutParams ip=lp(-1,-2); ip.topMargin=18; page.addView(inboxCard,ip);
        LinearLayout ih=row(); ih.setPadding(16,15,16,15); inboxCard.addView(ih);
        inboxTitle=text("Pesan masuk · 0",15,white,true); ih.addView(inboxTitle);
        inboxList=column(); inboxCard.addView(inboxList);
        emptyInbox();

        LinearLayout readCard=column(); readCard.setPadding(17,18,17,18); readCard.setBackground(shape(panel,22,line));
        LinearLayout.LayoutParams rcp=lp(-1,-2); rcp.topMargin=14; page.addView(readCard,rcp);
        readerTitle=text("Pilih pesan untuk membaca",18,white,true); readCard.addView(readerTitle);
        readerMeta=text("Isi email akan ditampilkan di sini.",12,muted,false); readerMeta.setPadding(0,8,0,0); readCard.addView(readerMeta);
        readerBody=text("✉️",14,white,false); readerBody.setPadding(0,18,0,8); readCard.addView(readerBody);

        TextView footer=text("Didukung Mail.tm API · Temporary email",11,muted,false);
        footer.setGravity(Gravity.CENTER); footer.setPadding(0,22,0,0); page.addView(footer);

        createButton.setOnClickListener(v -> createMailbox());
        refreshButton.setOnClickListener(v -> loadMessages(true));
        copyButton.setOnClickListener(v -> {
            if (email.isEmpty()) return;
            ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Temporary email",email));
            toast("Alamat email disalin");
        });
    }
    private void emptyInbox() {
        inboxList.removeAllViews();
        TextView e=text("📭\n\nInbox masih kosong\nEmail masuk akan muncul di sini.",13,muted,false);
        e.setGravity(Gravity.CENTER); e.setPadding(12,30,12,30); inboxList.addView(e);
        inboxTitle.setText("Pesan masuk · 0");
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    private JSONObject api(String path, String method, JSONObject body, boolean auth) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("Accept","application/json");
        if (auth && !token.isEmpty()) c.setRequestProperty("Authorization","Bearer "+token);
        if (body!=null) {
            c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json");
            try(OutputStream os=c.getOutputStream()){os.write(body.toString().getBytes(StandardCharsets.UTF_8));}
        }
        int code=c.getResponseCode();
        InputStream is=(code>=200 && code<300)?c.getInputStream():c.getErrorStream();
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(is!=null){byte[] buf=new byte[4096];int n;while((n=is.read(buf))!=-1)out.write(buf,0,n);}
        String raw=out.toString("UTF-8"); c.disconnect();
        if(code<200||code>=300) throw new Exception("API "+code+": "+raw);
        return raw.isEmpty()?new JSONObject():new JSONObject(raw);
    }
    private void createMailbox() {
        if(loading)return; loading=true; createButton.setEnabled(false); createButton.setText("Menyiapkan...");
        token=""; email=""; selectedId=""; address.setText("Sedang membuat inbox...");
        status.setText("● Menghubungkan"); refreshButton.setEnabled(false); emptyInbox();
        readerTitle.setText("Menyiapkan inbox"); readerMeta.setText("Mohon tunggu..."); readerBody.setText("");
        worker.execute(() -> {
            try {
                JSONObject domains=api("/domains","GET",null,false);
                JSONArray list=domains.optJSONArray("hydra:member");
                if(list==null || list.length()==0) throw new Exception("Domain email tidak tersedia.");
                JSONObject created=null; String pass="", addr="";
                Exception last=null;
                for(int i=0;i<5 && created==null;i++){
                    JSONObject d=list.getJSONObject((int)(Math.random()*list.length()));
                    String domain=d.optString("domain");
                    addr="inbox"+UUID.randomUUID().toString().replace("-","").substring(0,12)+"@"+domain;
                    pass=UUID.randomUUID().toString()+"A9!";
                    JSONObject b=new JSONObject(); b.put("address",addr); b.put("password",pass);
                    try{created=api("/accounts","POST",b,false);}catch(Exception ex){last=ex;}
                }
                if(created==null) throw (last==null?new Exception("Gagal membuat akun"):last);
                JSONObject b=new JSONObject(); b.put("address",addr); b.put("password",pass);
                JSONObject auth=api("/token","POST",b,false);
                String newToken=auth.getString("token");
                final String fAddr=addr, fPass=pass, fToken=newToken;
                handler.post(() -> {
                    email=fAddr; password=fPass; token=fToken; loading=false;
                    address.setText(email); status.setText("● Inbox aktif");
                    createButton.setEnabled(true); createButton.setText("✦  Buat email baru");
                    refreshButton.setEnabled(true); toast("Email berhasil dibuat");
                    loadMessages(false);
                });
            }catch(Exception ex){ fail(ex.getMessage()); }
        });
    }
    private void fail(String message) {
        handler.post(() -> {
            loading=false; createButton.setEnabled(true); createButton.setText("✦  Buat email baru");
            status.setText("● Gagal"); address.setText("Tidak dapat membuat email");
            readerTitle.setText("Gagal menghubungi layanan"); readerMeta.setText(message==null?"Periksa koneksi internet.":message);
            readerBody.setText("Coba lagi beberapa saat.");
            toast("Gagal: "+(message==null?"koneksi API":message));
        });
    }
    private void loadMessages(boolean notify) {
        if(token.isEmpty())return;
        worker.execute(() -> {
            try {
                JSONObject data=api("/messages","GET",null,true);
                JSONArray arr=data.optJSONArray("hydra:member"); if(arr==null)arr=new JSONArray();
                JSONArray finalArr=arr;
                handler.post(() -> renderMessages(finalArr));
            }catch(Exception ex){if(notify)handler.post(()->toast("Inbox gagal dimuat: "+ex.getMessage()));}
        });
    }
    private void renderMessages(JSONArray arr) {
        inboxList.removeAllViews(); inboxTitle.setText("Pesan masuk · "+arr.length());
        if(arr.length()==0){emptyInbox();return;}
        for(int i=0;i<arr.length();i++){
            JSONObject m=arr.optJSONObject(i); if(m==null)continue;
            String id=m.optString("id"), from=m.optJSONObject("from")==null?"Pengirim tidak diketahui":m.optJSONObject("from").optString("address");
            String subject=m.optString("subject","(Tanpa subjek)"), intro=m.optString("intro","");
            LinearLayout item=new LinearLayout(this); item.setOrientation(LinearLayout.VERTICAL); item.setPadding(15,13,15,13);
            item.setBackground(shape(id.equals(selectedId)?panel2:panel,0,id.equals(selectedId)?purple:line));
            TextView f=text(from,12,white,true); item.addView(f);
            TextView s=text(subject,14,white,true); s.setPadding(0,4,0,2); item.addView(s);
            TextView p=text(intro,11,muted,false); item.addView(p);
            inboxList.addView(item,lp(-1,-2));
            item.setOnClickListener(v -> openMessage(id));
        }
    }
    private void openMessage(String id) {
        selectedId=id; readerTitle.setText("Memuat pesan..."); readerMeta.setText(""); readerBody.setText("");
        worker.execute(() -> {
            try{
                JSONObject m=api("/messages/"+URLEncoder.encode(id,"UTF-8"),"GET",null,true);
                String subject=m.optString("subject","(Tanpa subjek)");
                JSONObject from=m.optJSONObject("from"); String sender=from==null?"Tidak diketahui":from.optString("address");
                String body=m.optString("text",m.optString("intro","Pesan tidak memiliki teks."));
                handler.post(() -> {
                    readerTitle.setText(subject); readerMeta.setText("DARI: "+sender+"\nTANGGAL: "+m.optString("createdAt"));
                    readerBody.setText(body); toast("Pesan dibuka");
                });
            }catch(Exception ex){handler.post(()->{readerTitle.setText("Pesan gagal dibuka");readerMeta.setText(ex.getMessage());});}
        });
    }
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(poll);handler.postDelayed(poll,10000);}
    @Override protected void onPause(){handler.removeCallbacks(poll);super.onPause();}
    @Override protected void onDestroy(){worker.shutdownNow();handler.removeCallbacks(poll);super.onDestroy();}
}
