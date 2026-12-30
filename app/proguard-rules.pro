# 保留 WebView JS 交互相关类（如后续接入 Bridge）
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
