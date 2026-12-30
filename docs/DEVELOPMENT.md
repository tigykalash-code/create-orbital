# Разработка и проверка

## Требования

- 64-битный JDK 21.
- Git.
- Интернет для первого скачивания Gradle, зависимостей Minecraft / NeoForge и Stage 2 compatibility artifacts.
- IntelliJ IDEA или другая IDE с поддержкой Gradle.

## Сборка и проверка совместимости

Windows PowerShell:

    .\\gradlew.bat clean verifyCompatibilityArtifacts build

Linux / macOS:

    ./gradlew clean verifyCompatibilityArtifacts build

Задача `verifyCompatibilityArtifacts` разрешает точные публикации Create, Sable, Create Aeronautics и Create Propulsion: Simulated из Modrinth Maven. Это проверка доступности файлов, а не запуск игры и не доказательство их совместной работоспособности.

Результат:

    build/libs/create_orbital-0.1.0-dev.1.jar

## Запуск dev-клиента

    ./gradlew runClient

На Windows:

    .\\gradlew.bat runClient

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

## Проверки Stage 2

- `verifyCompatibilityArtifacts` успешно разрешает четыре закреплённых сторонних JAR.
- Затем вручную проверяется совместный запуск клиента и выделенного сервера.
- Затем тестируется сборка, сохранение и повторная загрузка физической конструкции.
- Фактические API-точки интеграции фиксируются в `docs/COMPATIBILITY.md` до написания адаптеров.

Не добавляйте новые зависимости Create / Aeronautics / Sable / Propulsion в опубликованные зависимости мода, пока не завершены проверки Stage 2.
