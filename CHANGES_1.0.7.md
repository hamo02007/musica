# ملفات تحديث «موسيقى» (بعد 1.0.6)

انسخ المجلدات كما هي إلى جذر المستودع واستبدل الملفات الموجودة.

## ملفات جديدة
- app/src/main/java/com/musiqa/app/data/Updater.kt            — التحقق من التحديثات وتنزيلها وتثبيتها
- app/src/main/java/com/musiqa/app/data/SpotifyAuth.kt        — تسجيل الدخول بحساب Spotify (PKCE)، اختياري
- app/src/main/java/com/musiqa/app/widget/Widgets.kt          — الودجتس الأربعة وأزرارها
- app/src/main/res/layout/widget_np_small.xml
- app/src/main/res/layout/widget_np_medium.xml
- app/src/main/res/layout/widget_np_large.xml
- app/src/main/res/layout/widget_recent_medium.xml
- app/src/main/res/xml/widget_np_small.xml, widget_np_medium.xml, widget_np_large.xml, widget_recent_medium.xml
- app/src/main/res/xml/file_paths.xml
- app/src/main/res/drawable/w_fill.xml, w_shade.xml, w_btn.xml, w_art_ph.xml, w_note.xml, w_play.xml, w_pause.xml, w_next.xml, w_prev.xml
- app/src/main/res/values/widget_strings.xml

## ملفات معدّلة (كاملة)
- app/src/main/AndroidManifest.xml
  + إذن REQUEST_INSTALL_PACKAGES
  + intent-filter لرابط الرجوع musiqa-login://callback على MainActivity
  + FileProvider لملف التحديث
  + مستقبلات الودجتس الأربعة وWidgetActions
- app/src/main/java/com/musiqa/app/MusiqaApp.kt
  + Updater.init و SpotifyAuth.init و Widgets.bind
- app/src/main/java/com/musiqa/app/MainActivity.kt
  + handleIntent (رابط Spotify، فتح ألبوم أو «قيد التشغيل» من الودجت)
  + onNewIntent
  + التحقق التلقائي من التحديثات وتنبيه عند توفر إصدار
  + onDestroy لإلغاء uiScope
- app/src/main/java/com/musiqa/app/ui/screens/SettingsPage.kt
  + مجموعتا «التحديثات» و«Spotify»، ومجموعتا «قوائمي على Spotify» و«شغّلته مؤخرًا على Spotify»
  + ActionRow أصبح يقبل enabled، وأُضيفت InfoRow وFieldRow وLinkRow
  + باقي الإعدادات كما هي
- RELEASE_NOTES.md

## لم يتغير
- build.gradle.kts و.github/workflows/build.yml وكل الملفات الأخرى.
