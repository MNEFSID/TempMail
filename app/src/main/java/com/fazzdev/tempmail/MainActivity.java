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

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setFontFeatureSettings("kern");
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(true);
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }
    private void pad(View v, int a) { v.setPadding(dp(a),dp(a),dp(a),dp(a)); }
    private Button button(String label, int color) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE);
        b.setTextSize(14); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setAllCaps(false); b.setLetterSpacing(0.01f);
        b.setMinHeight(dp(50)); b.setPadding(dp(12),0,dp(12),0);
        b.setBackground(shape(color, 16, 0));
        if (android.os.Build.VERSION.SDK_INT >= 21) b.setElevation(dp(2));
        return b;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setClipToPadding(false);
        scroll.setBackgroundColor(bg);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(18), dp(20), dp(30));
        scroll.addView(page);
        setContentView(scroll);

        // Brand header
        LinearLayout brand = row();
        page.addView(brand, lp(-1,-2));
        TextView logo = text("✉",23,white,true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(shape(purple,16,0));
        brand.addView(logo, lp(46,46));
        LinearLayout brandText = column();
        LinearLayout.LayoutParams btp = new LinearLayout.LayoutParams(0,-2,1);
        btp.leftMargin=dp(12); brand.addView(brandText,btp);
        brandText.addView(text("TempMail",20,white,true));
        TextView subBrand=text("INBOX SEMENTARA",9,muted,true);
        subBrand.setLetterSpacing(0.12f); brandText.addView(subBrand);
        TextView badge=text("PRIVATE",10,green,true);
        badge.setPadding(dp(10),dp(7),dp(10),dp(7));
        badge.setBackground(shape(panel2,30,line));
        brand.addView(badge);

        // Hero
        TextView eyebrow=text("EMAIL PRAKTIS & CEPAT",10,purple,true);
        eyebrow.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams ep=lp(-2,-2); ep.topMargin=dp(32); page.addView(eyebrow,ep);
        TextView headline=text("Email sementara,\nlangsung siap pakai.",30,white,true);
        headline.setLineSpacing(dp(2),1f);
        LinearLayout.LayoutParams hp=lp(-1,-2); hp.topMargin=dp(8); page.addView(headline,hp);
        TextView description=text("Buat alamat sekali pakai dan terima pesan tanpa memenuhi inbox utama.",14,muted,false);
        description.setLineSpacing(dp(3),1f);
        LinearLayout.LayoutParams descp=lp(-1,-2); descp.topMargin=dp(9); page.addView(description,descp);

        // Address card
        LinearLayout card=column();
        card.setPadding(dp(16),dp(17),dp(16),dp(16));
        card.setBackground(shape(panel,22,line));
        if(android.os.Build.VERSION.SDK_INT>=21) card.setElevation(dp(3));
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.topMargin=dp(24); page.addView(card,cp);
        LinearLayout top=row(); card.addView(top);
        TextView label=text("ALAMAT EMAIL KAMU",11,muted,true);
        label.setLetterSpacing(0.06f);
        top.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        status=text("● Belum dibuat",11,green,true); top.addView(status);

        address=text("Tekan tombol di bawah untuk membuat inbox",15,white,true);
        address.setGravity(Gravity.CENTER_VERTICAL);
        address.setPadding(dp(14),dp(16),dp(14),dp(16));
        address.setMinHeight(dp(58));
        address.setBackground(shape(bg,14,line));
        LinearLayout.LayoutParams ap=lp(-1,-2); ap.topMargin=dp(13); card.addView(address,ap);

        LinearLayout actions=row();
        LinearLayout.LayoutParams acp=lp(-1,-2); acp.topMargin=dp(12); card.addView(actions,acp);
        copyButton=button("Salin alamat",panel2);
        actions.addView(copyButton,new LinearLayout.LayoutParams(0,dp(50),1));
        createButton=button("＋  Buat email",purple);
        LinearLayout.LayoutParams c1=new LinearLayout.LayoutParams(0,dp(50),1);
        c1.leftMargin=dp(9); actions.addView(createButton,c1);

        refreshButton=button("↻   Perbarui inbox",panel2);
        refreshButton.setEnabled(false);
        LinearLayout.LayoutParams rp=lp(-1,46); rp.topMargin=dp(9); card.addView(refreshButton,rp);
        TextView note=text("Inbox diperiksa otomatis setiap 10 detik. Hindari menggunakan email sementara untuk data penting.",11,muted,false);
        note.setLineSpacing(dp(2),1f);
        note.setPadding(dp(2),dp(12),dp(2),0); card.addView(note);

        // Inbox section
        LinearLayout inboxCard=column();
        inboxCard.setBackground(shape(panel,20,line));
        LinearLayout.LayoutParams ip=lp(-1,-2); ip.topMargin=dp(18); page.addView(inboxCard,ip);
        LinearLayout ih=row(); ih.setPadding(dp(16),dp(15),dp(16),dp(14)); inboxCard.addView(ih);
        inboxTitle=text("Pesan masuk  ·  0",17,white,true); ih.addView(inboxTitle);
        inboxList=column(); inboxCard.addView(inboxList);
        emptyInbox();

        // Message reader
        LinearLayout readCard=column();
        readCard.setPadding(dp(17),dp(17),dp(17),dp(18));
        readCard.setBackground(shape(panel,20,line));
        LinearLayout.LayoutParams rcp=lp(-1,-2); rcp.topMargin=dp(14); page.addView(readCard,rcp);
        TextView readLabel=text("DETAIL PESAN",10,purple,true);
        readLabel.setLetterSpacing(0.12f); readCard.addView(readLabel);
        readerTitle=text("Pilih pesan untuk membaca",17,white,true);
        LinearLayout.LayoutParams rtp=lp(-1,-2); rtp.topMargin=dp(9); readCard.addView(readerTitle,rtp);
        readerMeta=text("Isi email akan ditampilkan di sini.",12,muted,false);
        readerMeta.setLineSpacing(dp(2),1f);
        readerMeta.setPadding(0,dp(7),0,0); readCard.addView(readerMeta);
        readerBody=text("✉",14,white,false);
        readerBody.setPadding(0,dp(18),0,dp(8)); readCard.addView(readerBody);

        TextView footer=text("DIDUKUNG MAIL.TM API  ·  TEMPORARY EMAIL",9,muted,true);
        footer.setLetterSpacing(0.06f); footer.setGravity(Gravity.CENTER);
        footer.setPadding(0,dp(23),0,0); page.addView(footer);

        createButton.setOnClickListener(v -> createMailbox());
        refreshButton.setOnClickListener(v -> loadMessages(true));
        copyButton.setOnClickListener(v -> {
            if (email.isEmpty()) { toast("Buat alamat email terlebih dahulu"); return; }
            ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Temporary email",email));
            toast("Alamat email disalin");
        });
    }
    private void emptyInbox() {
        inboxList.removeAllViews();
        TextView e=text("✉\n\nInbox masih kosong\nEmail yang masuk akan muncul di sini.",13,muted,false);
        e.setGravity(Gravity.CENTER); e.setLineSpacing(dp(3),1f);
        e.setPadding(dp(12),dp(28),dp(12),dp(30)); inboxList.addView(e);
        inboxTitle.setText("Pesan masuk · 0");
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    private JSONObject api(String path, String method, JSONObject body, boolean auth) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("Accept","application/ld+json, application/json;q=0.9");
        c.setRequestProperty("User-Agent","TempMail-Android/1.0");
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
        if(raw.trim().isEmpty()) return new JSONObject();

        // Mail.tm-compatible servers may return a bare JSON array for collection endpoints.
        // Normalize it to the Hydra collection shape used by the rest of this app.
        String payload = raw.trim();
        if(payload.startsWith("[")) {
            JSONObject wrapper = new JSONObject();
            wrapper.put("hydra:member", new JSONArray(payload));
            return wrapper;
        }
        if(!payload.startsWith("{")) {
            throw new Exception("Respons server bukan JSON object/array: " + payload.substring(0, Math.min(160, payload.length())));
        }
        return new JSONObject(payload);
    }
    private void createMailbox() {
        if(loading)return; loading=true; createButton.setEnabled(false); createButton.setText("Menyiapkan...");
        token=""; email=""; selectedId=""; address.setText("Sedang membuat inbox...");
        status.setText("● Menghubungkan"); refreshButton.setEnabled(false); emptyInbox();
        readerTitle.setText("Menyiapkan inbox"); readerMeta.setText("Mohon tunggu..."); readerBody.setText("");
        worker.execute(() -> {
            try {
                JSONObject domains=api("/domains?page=1","GET",null,false);
                JSONArray rawList=domains.optJSONArray("hydra:member");
                if(rawList==null) rawList=domains.optJSONArray("member");
                if(rawList==null) throw new Exception("Format daftar domain tidak dikenali. Respons: "+domains.toString().substring(0,Math.min(220,domains.toString().length())));

                // Only use domains that Mail.tm currently marks as active and public.
                ArrayList<String> availableDomains=new ArrayList<>();
                for(int i=0;i<rawList.length();i++){
                    JSONObject item=rawList.optJSONObject(i);
                    if(item==null) continue;
                    String domain=item.optString("domain","").trim();
                    boolean active=item.optBoolean("isActive",true);
                    boolean isPrivate=item.optBoolean("isPrivate",false);
                    if(!domain.isEmpty() && active && !isPrivate && domain.contains(".") && !domain.contains(" ")) {
                        availableDomains.add(domain);
                    }
                }
                if(availableDomains.isEmpty()) {
                    int total=domains.optInt("hydra:totalItems",rawList.length());
                    throw new Exception("Mail.tm tidak menyediakan domain publik yang aktif saat ini (terdeteksi "+total+" domain). Coba lagi beberapa saat. Tidak memakai domain contoh agar akun tidak gagal dibuat.");
                }
                JSONObject created=null; String pass="", addr="";
                Exception last=null;
                for(int i=0;i<Math.min(5,availableDomains.size()*2) && created==null;i++){
                    String domain=availableDomains.get((int)(Math.random()*availableDomains.size()));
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
            LinearLayout item=new LinearLayout(this); item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(15),dp(13),dp(15),dp(13));
            item.setBackground(shape(id.equals(selectedId)?panel2:panel,12,id.equals(selectedId)?purple:line));
            TextView f=text(from,12,white,true); item.addView(f);
            TextView s=text(subject,14,white,true); s.setPadding(0,dp(4),0,dp(2)); item.addView(s);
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
