# راز نیایش برای اندروید

این پروژه یک پوسته اندرویدی سبک برای وب‌اپ رسمی راز نیایش است.

- حداقل نسخه اندروید: Android 6.0 (API 23)
- نسخه هدف: Android 14 (API 34)
- شناسه بسته: com.razniyayesh.app
- وب‌سایت: https://najanajin110-jpg.github.io/bitcoin-monitor-/

## ساخت APK

از پوشه android اجرا کنید:

```bash
gradle assembleDebug
```

خروجی:

`app/build/outputs/apk/debug/app-debug.apk`

در GitHub Actions نیز با هر تغییر در پوشه android روی شاخه raz-niyayesh، فایل APK به‌صورت artifact ساخته می‌شود.


Build workflow updated to remove conflicting Kotlin JDK compatibility artifacts and package both APK and ZIP install bundle.
