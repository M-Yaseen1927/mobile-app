ShopHub Android App (store + admin, ek hi app)
===============================================
Yeh app aap ki live website (https://shopshub.free.je) ko app ki shakal mein kholti hai.
Isliye app mein jo bhi change ho (products, orders, chat, AI) woh website ke server par hi save hota hai
aur website par bhi nazar aata hai, aur website ka design bilkul wahi rehta hai.

APK banane ke 2 tareeqe
-----------------------
A) Android Studio (PC par)
   1. Android Studio install karein, File > Open > yeh ShopHub-Android folder.
   2. Gradle sync hone dein.
   3. Build > Build Bundle(s) / APK(s) > Build APK(s).
   4. APK yahan milegi: app/build/outputs/apk/debug/app-debug.apk

B) GitHub Actions (PC ke bagair)
   1. Is folder ko ek GitHub repo mein upload karein (.github folder samet).
   2. Repo > Actions > "Build APK" > Run workflow.
   3. Khatam hone par "ShopHub-apk" artifact download karein.

Phone mein install
------------------
APK phone mein bhejein, kholen, "Unknown sources" allow karein, Install.

Domain badalni ho to
--------------------
- app/build.gradle mein SITE_HOST
- app/src/main/res/xml/shortcuts.xml ke 4 URLs

Admin
-----
App kholte hi store khulta hai. Admin ke liye app icon ko long-press karein: Admin Panel,
Orders, Support Inbox, Add Product. Ya website ke normal links se.

Hadood (ImaanDari se)
---------------------
- Yeh APK mere sandbox mein build/test nahi hui (Android SDK nahi thi).
- Google sign-in external browser mein khulta hai (Google WebView mein OAuth block karta hai); email/password app mein chalta hai.
- Web push notifications aur browser voice-recognition WebView mein nahi chalte.
- Release build debug key se sign hoti hai; Play Store ke liye apni keystore lagayein.
