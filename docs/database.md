# PostgreSQL

для [демо](../README.md) достаточно запустить скрипт из корня проекта. если нужны реальные матчи, можно поднять базу в Docker и запустить бэк отдельно.

скрипт ищет PostgreSQL в `C:\Program Files\PostgreSQL\18\bin`. если у тебя он в другой папке, укажи её через `-PgBin` в командах Demo и Verify.

## Docker Compose

нужны Docker Compose, JDK 17+ и Maven. команды ниже для PowerShell.

при первом запуске задай два разных пароля. сохрани их для следующего запуска, т.к. при смене переменных пароль в уже созданной базе останется старым.

```powershell
$env:COURSEWORK_PG_ADMIN_PASSWORD = (Get-Credential -UserName coursework_local_admin -Message 'Пароль PostgreSQL').GetNetworkCredential().Password
$env:COURSEWORK_APP_PASSWORD = (Get-Credential -UserName coursework_app -Message 'Пароль для подключения бэка, минимум 16 символов').GetNetworkCredential().Password
docker compose -f scripts/portable/compose.yaml up -d --wait
```

при создании тома [init-db.sql](../scripts/portable/init-db.sql) выполняет [скрипты из db](../db/). база остаётся в томе после остановки контейнера.

```powershell
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:55433/deadlock_coursework'
$env:DB_USERNAME = 'coursework_app'
$env:DB_PASSWORD = $env:COURSEWORK_APP_PASSWORD
$env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL = 'admin@coursework.invalid'
$env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD = (Get-Credential -UserName $env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL -Message 'Пароль для входа на сайт, минимум 12 символов').GetNetworkCredential().Password
$env:DEADLOCK_SYNC_ENABLED = 'true'
mvn clean package
java -jar target/deadlock-stats-1.0.0.jar
```

логин и пароль для сайта задаются при создании аккаунта. открой http://127.0.0.1:18080/. чтобы остановить бэк, нажми Ctrl+C, затем выполни

```powershell
docker compose -f scripts/portable/compose.yaml stop
```

## загрузка матчей

первый запрос к [Deadlock API](https://api.deadlock-api.com/v1/matches/recently-fetched) уходит через 15 секунд после запуска. дальше приложение ждёт 10 минут после каждой загрузки. за раз добавляется до двух новых матчей 6 на 6. повторные match_id пропускаются.

- `DEADLOCK_SYNC_ENABLED` включает загрузку по таймеру. по умолчанию выключена.
- `DEADLOCK_SYNC_DELAY_MS` задаёт интервал в миллисекундах, по умолчанию 600000.
- `DEADLOCK_SYNC_LIMIT` задаёт число матчей за раз, от 1 до 20.

для разовой загрузки добавь к команде запуска JAR `--deadlock.sync.once=true`. для чтения сохранённых ответов из папки добавь `--deadlock.sync.replay-dir=путь`. в ней нужны файлы `heroes.json`, `items.json` и `m-<id>.json`.

## если уже есть дамп с лаб

`course-db.ps1` рассчитан на конкретный дамп `deadlock_public.backup`. в репозитории его нет. скрипт проверяет контрольную сумму и восстанавливает копию в отдельный кластер на порту 55432.

```powershell
.\scripts\course-db.ps1 -Action Init -Backup '..\Deadlock\evidence\backup\deadlock_public.backup'
.\scripts\course-app.ps1 -Action Start
```

`Start` включает импорт. пароль сайта хранится в профиле Windows. чтобы скопировать его в буфер, выполни

```powershell
$cred = .\scripts\course-app.ps1 -Action Credential
$cred.GetNetworkCredential().Password | Set-Clipboard
```

для остановки выполни `.\scripts\course-app.ps1 -Action Stop`, затем `.\scripts\course-db.ps1 -Action Stop`.

## обновление старого тома Compose

если том создан до добавления проверки сессий, останови бэк, сделай резервную копию базы и выполни

```powershell
docker compose -f scripts/portable/compose.yaml exec -T database psql -X -v ON_ERROR_STOP=1 -U coursework_local_admin -d deadlock_coursework -f /course-db/05_trigger.sql -f /course-db/10_web_accounts.sql -c "GRANT SELECT, INSERT, DELETE, UPDATE (password_hash, session_version) ON public.web_accounts TO coursework_app"
```
