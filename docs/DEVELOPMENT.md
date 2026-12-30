# Разработка и проверка

## Требования

- 64-битный JDK 21.
- Git.
- Интернет для первого скачивания Gradle и зависимостей Minecraft / NeoForge.
- IntelliJ IDEA или другая IDE с поддержкой Gradle.

## Сборка

Windows PowerShell:

    .\gradlew.bat clean build

Linux / macOS:

    ./gradlew clean build

Результат:

    build/libs/create_orbital-0.1.0-dev.1.jar

## Запуск dev-клиента

    ./gradlew runClient

На Windows:

    .\gradlew.bat runClient

## Запуск dev-сервера

    ./gradlew runServer

Для первого запуска локального dev-сервера необходимо принять EULA в каталоге запуска. Не распространяйте этот dev-каталог как часть мода.

## Проверки Stage 1

- Gradle Wrapper запускается на JDK 21.
- Gradle конфигурирует NeoForge 1.21.1.
- Java-класс CreateOrbital компилируется.
- Метаданные мода генерируются из шаблона.
- Задача build завершается успешно.
- GitHub Actions загружает собранный JAR как артефакт.

## Изменение зависимостей

Не добавляйте зависимости Create / Aeronautics / Sable / Propulsion, пока не проверены точные артефакты, API и совместный запуск для Minecraft 1.21.1 NeoForge. Результаты проверки фиксируются в документации и CI.
