# Блокировка экрана (Screen Lock Tile)

Android-приложение: плитка в шторке быстрых настроек, которая одним тапом
блокирует касания экрана. Удобно, когда YouTube или другой плеер играет
в фоне и случайные тапы не должны ничего нажимать.

## Как это работает

- **Плитка «Блокировка экрана»** в шторке (Quick Settings Tile): тап —
  включить/выключить блокировку.
- Полноэкранный прозрачный оверлей поглощает все касания, при этом кнопки
  питания и громкости продолжают работать (`FLAG_NOT_FOCUSABLE`).
- Разблокировка без шторки: удерживать круглый значок в правом нижнем углу
  экрана 2 секунды.
- Оверлей держит foreground-служба (`specialUse`), поэтому блокировка не
  снимается системой.
- На Android 13+ приложение может предложить добавить плитку системным
  диалогом (`StatusBarManager.requestAddTileService`).

## Сборка

Требуется JDK 17.

```sh
# восстановить Gradle-обвязку, если файлов нет (обычно они уже в репозитории)
sh setup-wrapper.sh

# собрать debug-APK
sh gradlew assembleDebug
```

Готовый APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Частые проблемы

- `GradleWrapperMain not found` в Android Studio — запустите `sh setup-wrapper.sh`,
  он восстановит недостающие файлы обвязки.
- `gradlew: Permission denied` — выполните `chmod +x gradlew` или запускайте
  через `sh gradlew ...`.

## Автоматическая сборка

При каждом push в `main` GitHub Actions собирает debug-APK — workflow
`.github/workflows/build-apk.yml`. Артефакт `app-debug-apk` доступен на
вкладке **Actions** репозитория.

## Установка

1. Установите APK.
2. Откройте приложение и выдайте разрешение «Поверх других окон».
3. Добавьте плитку: через кнопку в приложении (Android 13+) или вручную —
   шторка → изменить → перетащить «Блокировка экрана».

## Структура

```
app/src/main/java/com/example/screenlock/
  LockTileService.kt    — плитка шторки (TileService)
  TouchBlockService.kt  — foreground-служба с блокирующим оверлеем
  LockState.kt          — состояние блокировки (SharedPreferences)
  MainActivity.kt       — экран управления (UI без XML)
```

Минимальная версия Android: 8.0 (API 24). Целевая: Android 14 (API 34).
