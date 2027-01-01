# ملفات هذا التحديث

## ملفات جديدة
- app/src/main/java/com/musiqa/app/data/ArtTheme.kt  — استخراج أكثر 3 ألوان من الغلاف الحالي
- app/src/main/java/com/musiqa/app/data/FontLib.kt   — مكتبة الخطوط وتنزيلها
- app/src/main/res/drawable/ic_mono.xml              — طبقة الأيقونة أحادية اللون للأيقونات الملوّنة بالسمة

## ملفات معدّلة (تُستبدل كاملة)
- app/src/main/java/com/musiqa/app/MusiqaApp.kt                  + ArtTheme.bind
- app/src/main/java/com/musiqa/app/data/Store.kt                 + artTheme و accent و fontAr و fontLa
- app/src/main/java/com/musiqa/app/ui/theme/Theme.kt             + themedColors و ACCENTS وخطوط المكتبة وانتقال الألوان
- app/src/main/java/com/musiqa/app/ui/screens/SettingsPage.kt    + مجموعتا الألوان والخطوط، وحذف Spotify وملاحظة المصادر
- app/src/main/java/com/musiqa/app/ui/screens/PodcastScreen.kt   − قسم لصق روابط Spotify فقط
- app/src/main/res/drawable/ic_bg.xml, ic_fg.xml                 — الأيقونة الجديدة
- app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml             — يستخدم ic_mono للطبقة أحادية اللون
- RELEASE_NOTES.md

## لم يتغير
- MainActivity.kt وWidgets.kt وSpotifyAuth.kt وSpotify.kt والـ manifest وbuild.gradle.kts والـ workflow.
