package com.example.no_adyoutubeviewer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils; // Cần import cái này cho phần Fix
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private WebView myWebView;
    private EditText inputVideoId;
    private WebAppInterface webInterface;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Giả lập dữ liệu nhạy cảm của người dùng trong SharedPreferences
        SharedPreferences prefs = getSharedPreferences("AppConfig", Context.MODE_PRIVATE);
        if (!prefs.contains("auth_token")) {
            prefs.edit().putString("auth_token", "SECRET_TOKEN_12345").apply();
            prefs.edit().putString("theme", "dark").apply();
        }

        myWebView = findViewById(R.id.webView);
        inputVideoId = findViewById(R.id.inputVideoId);
        Button btnWatch = findViewById(R.id.btnWatch);
        Button btnTheme = findViewById(R.id.btnToggleTheme);


        // Bật JavaScript là bắt buộc cho YouTube, nhưng kết hợp với addJavascriptInterface là nguy hiểm
        myWebView.getSettings().setJavaScriptEnabled(true);
        myWebView.getSettings().setDomStorageEnabled(true);

        webInterface = new WebAppInterface(this);
        // [VULNERABLE CODE]
        // Cho phép JS gọi Java Object
        // Hacker có thể gọi window.AndroidInternal.getUserSetting('auth_token')
//        myWebView.addJavascriptInterface(webInterface, "AndroidInternal");
        // [FIX]: xóa luôn, không cho phép truy cập

        myWebView.setWebChromeClient(new WebChromeClient());
        myWebView.setWebViewClient(new WebViewClient());

        applyTheme();

        btnWatch.setOnClickListener(v -> loadVideo(inputVideoId.getText().toString()));

        // Nút đổi theme (dùng để test Interface bridge)
        btnTheme.setOnClickListener(v -> {
            String current = prefs.getString("theme", "light");
            String newTheme = "dark".equals(current) ? "light" : "dark";
            prefs.edit().putString("theme", newTheme).apply();
            applyTheme();
        });

        handleIntent(getIntent());
    }

    private void applyTheme() {
        // Hàm này gọi xuống Interface để lấy setting (mô phỏng logic app)
        String theme = webInterface.getUserSetting("theme");
        int color = "dark".equals(theme) ? 0xFF121212 : 0xFFFFFFFF;
        View mainLayout = findViewById(R.id.main_layout);
        if (mainLayout != null) mainLayout.setBackgroundColor(color);
    }

    private void handleIntent(Intent intent) {
        // Deep Link Handler: app://youtubeviewer?id=...
        String action = intent.getAction();
        Uri data = intent.getData();

        if (Intent.ACTION_VIEW.equals(action) && data != null) {
            String videoId = data.getQueryParameter("id");
            if (videoId != null) {
                inputVideoId.setText(videoId);
                loadVideo(videoId);
            }
        }
    }

    private void loadVideo(String videoId) {
        String bgColor = "dark".equals(webInterface.getUserSetting("theme")) ? "black" : "white";
        String textColor = "dark".equals(webInterface.getUserSetting("theme")) ? "white" : "black";

        // [VULNERABLE CODE] - Reflected XSS
        // Cộng chuỗi trực tiếp mà không sanitize đầu vào videoId
        // Payload: <img src=x onerror=alert('HACKED')>
//        String html = "<html><body style='background:" + bgColor + ";color:" + textColor + "'>" +
//                "<h2>Now Playing: " + videoId + "</h2>" +
//                "<iframe width='100%' height='300' src='https://www.youtube.com/embed/" + videoId + "'></iframe>" +
//                "</body></html>";

        // [FIX]
        // Encode các ký tự đặc biệt (<, >, ", ') thành HTML entities
        String safeVideoId = TextUtils.htmlEncode(videoId);
        String html = "<html><body style='background:" + bgColor + ";color:" + textColor + "'>" +
                "<h2>Now Playing: " + safeVideoId + "</h2>" +
                "<iframe width='100%' height='300' src='https://www.youtube.com/embed/" + safeVideoId + "'></iframe>" +
                "</body></html>";


        myWebView.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null);
    }

    public static class WebAppInterface {
        Context mContext;
        WebAppInterface(Context c) {
            mContext = c;
        }
        @JavascriptInterface
        public String getUserSetting(String key) {
            SharedPreferences prefs = mContext.getSharedPreferences("AppConfig", Context.MODE_PRIVATE);
             return prefs.getString(key, "null");
        }
    }
}