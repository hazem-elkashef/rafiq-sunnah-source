# كيف بُنيت نسخة جوجل بلاي

الملف: `rafiq-hifz-alsunnah-1.3.1-play.aab`
sha256: 3d54a91fe5936278d6f39768c22aead27fe9af695adad4acf87488fecceab94a

## المتطلبات
- JDK 17
- Gradle 8.7
- Android SDK: platform android-36، build-tools 36.0.0
- ملف التوقيع: `~/keystore/rafiq.jks` (alias: rafiq) — **غير مرفق مع هذا الأرشيف**

## كلمة سر التوقيع
كلمة السر غير موجودة في أي ملف داخل هذا الأرشيف. تُصدَّر وقت البناء:
```
export RAFIQ_STORE_PASSWORD='...'   # كلمة سر الـ keystore
export RAFIQ_KEY_PASSWORD='...'     # كلمة سر المفتاح؛ إن لم تُضبط يُستخدم الأولى
```
بدونها يفشل توقيع نسخة release بخطأ من Gradle، وهذا مقصود.

## الأوامر
```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk>
gradle :app:bundlePlayRelease
```
الناتج: `app/build/outputs/bundle/playRelease/app-play-release.aab`

## الفرق بين النكهتين
- `direct`: تحديث ذاتي (SELF_UPDATE=true)، وفيه صلاحية REQUEST_INSTALL_PACKAGES — هذه هي النسخة التي تُوزَّع كملف APK.
- `play`: بلا تحديث ذاتي وبلا تلك الصلاحية — هذه التي تُرفع إلى Play Console.

## ملاحظات
- `compileSdk 36` مع AGP 8.3.2 يحتاج `android.suppressUnsupportedCompileSdk=36` في `gradle.properties` (موجود).
- التوقيع يقرأ كلمة السر من متغيّرَي البيئة أعلاه فقط؛ لا كلمة سر في `app/build.gradle` ولا في `README.md`.
- تحقّقنا: بناء الأرشيف بالأمر أعلاه أنتج ملفًا مطابقًا بايتًا ببايت للـAAB المرفق (نفس sha256).
