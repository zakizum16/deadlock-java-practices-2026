# Deadlock Stats · Java / Spring Boot

Семестровый проект по пяти практикам: вместо учебной библиотеки — статистика Deadlock на **изолированной копии** исходной PostgreSQL-БД. Старый сайт и основная БД не изменяются. Цель: автоматически добавлять реальные матчи и предоставлять защищённый REST API.

## Запуск для проверки на Windows

Нужны JDK 17 или новее, Maven 3.9+ (подойдёт встроенный в IntelliJ IDEA) и PostgreSQL 18 с утилитами командной строки. При первой сборке Maven скачивает зависимости. Для команд ниже не нужны исходный дамп, Docker и работающая служба PostgreSQL. Временный кластер слушает только 127.0.0.1 на порту 55434.

В PowerShell из корня проекта выполните по очереди

```powershell
.\scripts\test-portable-db.ps1 -Mode Verify
.\scripts\test-portable-db.ps1 -Mode Demo
```

Первая команда выполняет `clean verify` с двумя отдельными тестами PostgreSQL. Вторая создаёт демонстрационный матч 6 × 6, собирает JAR и запрашивает временный пароль администратора. Используйте минимум 12 символов и максимум 72 байта UTF-8. Откройте http://127.0.0.1:18080/ и войдите как `admin@coursework.invalid`. Для Postman используйте тот же временный пароль в локальном Vault. Импорт из сети отключён. Завершите показ через Ctrl+C. При штатном завершении временный кластер удаляется. Если PostgreSQL установлен в другом месте, добавьте `-PgBin 'C:\путь\к\bin'`.

[Как показать пять практик](PLAN.md) · [API](API.md) · [Postman](examples/POSTMAN-DESKTOP.md) · [UML](docs/model.png) · [Проверка](docs/verification.md)

## Запуск с локальным архивом автора

Откройте PowerShell в корне проекта. Нужны Java 17+ (проверено: Temurin 25, release 17), Maven 3.9+ либо Maven из IntelliJ IDEA, PostgreSQL 18. Никаких служб Windows скрипты не устанавливают.

```powershell
# Проверить уже запущенное приложение и реальный API
.\scripts\course-app.ps1 -Action Status
.\scripts\course-app.ps1 -Action Smoke

# На уже настроенном ПК после перезагрузки
.\scripts\course-app.ps1 -Action Start

# Первый запуск со снимком автора
.\scripts\course-db.ps1 -Action Init
.\scripts\course-app.ps1 -Action Test
.\scripts\course-app.ps1 -Action Start
```

Команда Test выполняет clean verify с реальной отдельной PostgreSQL test-БД. Перед пересборкой запущенного JAR выполните Stop, затем Test и Start. Smoke проходит вход, чтение сводки, полный CRUD над одной временной синтетической записью и выход; удаляет только созданную им запись. Logs показывает журнал. Остановить приложение: `.\scripts\course-app.ps1 -Action Stop`; остановить БД-копию: `.\scripts\course-db.ps1 -Action Stop`.

**Как войти.** Открыть http://127.0.0.1:18080/ на том же ПК. Логин локального стенда: admin@coursework.invalid. Пароль генерируется при первом запуске и защищён Windows DPAPI. Получить **свой** учебный пароль для формы можно только из своего Windows-профиля: `$cred = .\scripts\course-app.ps1 -Action Credential`. Если работаете за своим ПК и нужен пароль для формы, `$cred.GetNetworkCredential().Password | Set-Clipboard` скопирует его в ваш буфер. Не отправляйте его в чат и не включайте в Git.

**На другом компьютере:** [README-database.md](README-database.md) описывает независимый Compose-стенд на localhost:55433 без исходного архива и без реальных игроков. После установки DB_URL, DB_USERNAME, DB_PASSWORD по инструкции выполните:

```powershell
mvn clean package
$env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL = 'admin@coursework.invalid'
$cred = Get-Credential -UserName $env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL -Message 'Создайте пароль от 12 символов до 72 байт UTF-8'
$env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD = $cred.GetNetworkCredential().Password
$env:DEADLOCK_SYNC_ENABLED = 'false'
java -jar target/deadlock-stats-1.0.0.jar
```

Обычный Maven без специальной test-БД запускает изолированные Mockito/H2 тесты, два теста PostgreSQL пропускаются. Для всех 32 тестов используйте Verify либо Test. Для другого ПК тестовый сервер и DB/SCHEMA должны быть изолированы; реальные тестовые переменные приведены в PostgresSyncTest.java.

## Импорт

Spring Scheduler начинает через 15 секунд и ждёт **10 минут после окончания** предыдущего прохода. По умолчанию до двух новых матчей за проход. Start включает таймер. Он действует только при работающих JVM, PostgreSQL и доступном API; это не служба Windows, не сбор всех матчей игры и не автоматический старт после перезагрузки. Прямой запуск JAR без параметра не включает загрузку.

Источник — https://api.deadlock-api.com/v1/matches/recently-fetched и метаданные отобранных матчей, плюс актуальные справочники. Проверяются стандартный режим и состав 6×6. MatchWriter записывает матч, игроков, героев, участия, покупки, способности и снимки статистики **одной транзакцией**. Поломанные записи откатываются целиком; повторный match_id пропускается. На временные сбои, 429/503/504 действует пауза. Применён лимит количества запросов и размера ответов. Разрешены только БД deadlock_coursework и deadlock_coursework_test.

Настройки: DEADLOCK_SYNC_ENABLED=true, DEADLOCK_SYNC_DELAY_MS=600000, DEADLOCK_SYNC_LIMIT=2 (1–20). Разовый живой проход при старте JAR: --deadlock.sync.once=true, затем веб-приложение продолжает работать. Для отдельной офлайн-демонстрации --deadlock.sync.replay-dir=... читает сохранённые m-*.json и справочники, это не live-импорт.

## Пять практик

| № | Содержание | В проекте |
|---|---|---|
| 1 | Spring Boot, 9 JPA-сущностей, связи, составные ключи, базовые интерфейсы | domain, repository, service, sync/MatchFeed |
| 2 | PostgreSQL, 9 JpaRepository, существующая схема и внешние ключи | db, repository, StatisticsService |
| 3 | CRUD всех 9 ресурсов, DTO, страницы, поиск, валидация, Postman | rest, examples |
| 4 | BCrypt, сессии, CSRF, роли USER и ADMIN | security, db/10_web_accounts.sql |
| 5 | JUnit 5, Mockito, репозитории, MockMvc, PostgreSQL, реальный HTTP | src/test, scripts |

Java-код в src/main/java/ru/etu/deadlock. Игровые players отличаются от аккаунтов сайта web_accounts. Для /api/accounts нужен ADMIN. Учетные записи читателей доступны для CRUD, администраторы защищены от изменения через API.

## Контракт API

- GET /api/auth/csrf возвращает имя заголовка и токен. Сохраните cookie. POST /api/auth/login принимает email/password JSON с CSRF. После входа получить свежий CSRF перед изменениями; GET /api/auth/me — имя и роль; POST /api/auth/logout — выход (204).
- Пути коллекций после /api/: heroes, players, matches, items, abilities, match-players, item-purchases, ability-upgrades, player-snapshots. GET коллекции поддерживает page с нуля и size 1–100; ответ: content, page, size, totalElements, totalPages. GET /{id} — детальная запись. Ключ событий: participantId:eventNo; ключ снимка: participantId:timeStampS.
- Чтение игровых данных доступно USER и ADMIN; изменение: ADMIN с действительным CSRF. POST коллекции — 201, PUT /{id} — 200, DELETE /{id} — 204. Ошибки: 400 (плохие поля), 401 (нет входа), 403 (роль/CSRF), 404 (нет записи), 409 (ограничение ключа).
- GET /api/stats/overview — число матчей, игроков, участий и топ-10 героев по частоте с победами. Поиск: GET /api/heroes/search?name=Silver; участники: GET /api/match-players/by-match/{matchId}.
- [Postman Desktop: 6 сценариев CRUD и поиска + 3 проверки входа](examples/POSTMAN-DESKTOP.md). В поиске используется только созданный и обновлённый в этом же сценарии герой. [План практик](PLAN.md).
