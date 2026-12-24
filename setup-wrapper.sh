#!/usr/bin/env sh
# Восстанавливает Gradle-обвязку, если её нет в репозитории: gradle-wrapper.jar —
# бинарный файл, его нельзя передать через GitHub API, поэтому jar, gradlew и
# gradlew.bat скачиваются из официального репозитория Gradle (тег v8.7.0 —
# та же версия, что в gradle-wrapper.properties).
set -e
cd "$(dirname "$0")"

BASE_URL="https://raw.githubusercontent.com/gradle/gradle/v8.7.0"

fetch() {
  if [ -s "$1" ]; then
    echo "OK: $1 уже на месте"
    return
  fi
  echo "Скачиваю $1 ..."
  curl -fL --retry 3 "$BASE_URL/$2" -o "$1"
  echo "OK: $1 готов"
}

mkdir -p gradle/wrapper

fetch gradlew gradlew
fetch gradlew.bat gradlew.bat
fetch gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.jar

if [ ! -s gradle/wrapper/gradle-wrapper.properties ]; then
  echo "ОШИБКА: отсутствует gradle/wrapper/gradle-wrapper.properties."
  echo "Скачайте его из репозитория или возьмите из архива релиза."
  exit 1
fi

chmod +x gradlew 2>/dev/null || true

echo "Gradle-обвязка готова. Сборка: sh gradlew assembleDebug"
