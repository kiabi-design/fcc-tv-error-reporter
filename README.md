# TV Диагностика (Android TV / Google TV)

1. Установите APK, откройте приложение.
2. «Включить мониторинг» — включите службу «TV Диагностика» в спец. возможностях.
3. Пользуйтесь телевизором, подключайте HDMI, воспроизводите проблему.
4. Запустите автотесты и тест HDMI, затем «Отчёт на телефон».

## Через adb (по желанию)
Ошибки всех приложений из системного лога:

    adb shell pm grant com.tvdiag android.permission.READ_LOGS

После этого выключите и снова включите службу. На Android 13+ система может
всё равно не отдавать лог в фоне.

Если меню спец. возможностей скрыто (команда заменяет список включённых служб):

    adb shell settings put secure enabled_accessibility_services com.tvdiag/com.tvdiag.MonitorService
    adb shell settings put secure accessibility_enabled 1
