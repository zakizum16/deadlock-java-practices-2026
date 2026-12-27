# PostgreSQL для проекта Deadlock

**Есть два независимых варианта запуска.** На ПК автора восстановлена отдельная копия исходного ИДЗ: 60 настоящих матчей. Для другого компьютера есть переносимый пустой стенд без персональных данных и дампа. Основная база и старый сайт не изменяются.

Для разового показа на Windows проще использовать [временный стенд](README.md) с командами Verify и Demo. Они создают новый кластер и автоматически загружают синтетические данные.

## Вариант A. Локальная копия на Windows (PostgreSQL 18)

Запуск из корня проекта в PowerShell. Скрипту нужны консольные утилиты PostgreSQL 18 и доступ на запись в локальный профиль Windows. Для установки в нестандартную папку можно добавить параметр `-PgBin 'C:\...\bin'`.

```powershell
# Один раз на компьютере с исходным архивом (см. его контрольную сумму ниже)
.\scripts\course-db.ps1 -Action Init -Backup '..\Deadlock\evidence\backup\deadlock_public.backup'
# Повторное включение после перезагрузки
.\scripts\course-db.ps1 -Action Start
# Установить DB_URL, DB_USERNAME, DB_PASSWORD только в этой PowerShell-сессии
.\scripts\course-db.ps1 -Action Env
# Проверить адрес, имя БД, число строк, ключи и права
.\scripts\course-db.ps1 -Action Check
```

База: `deadlock_coursework`, порт `127.0.0.1:55432`, пользователь приложения `coursework_app` (не суперпользователь, не может создавать базы и роли). Файлы кластера находятся в `%LOCALAPPDATA%\DeadlockCourseworkDev`, вне репозитория. Случайные пароли административного и прикладного пользователей защищены правами Windows и DPAPI. Прикладной пароль не надо печатать, отправлять другим или добавлять в Git. Права на доменные таблицы: чтение и CRUD; на таблицу логинов веб-приложения `web_accounts` SELECT, INSERT, DELETE и UPDATE только для password_hash и session_version. Пароли PostgreSQL не являются паролями входа пользователей в REST API.

Инициализация рассчитана на архив SHA-256 `F3E0B8BC1C00AB1F8541E286D89D8A1D7EC7F2D9BA3B051B9D026996DB4CBB0C`. Исходный файл не входит в переносимый проект. Попытка восстановления в непустую схему блокируется; файл дампа не исполняется на исходном сервере. После первого восстановления в учебной базе: 60 матчей, 720 участников, 720 записей игроков. Эти числа относятся к локальному архиву автора.

Для интеграционных тестов:

```powershell
.\scripts\course-db.ps1 -Action TestInit
.\scripts\course-db.ps1 -Action TestEnv
```

`deadlock_coursework_test` содержит только схему (данные теста создаёт сам тест). Тестовая база не подменяет 60 исходных матчей. После тестов вызовите `-Action Env`, чтобы вернуться к учебной копии. `-Action ApplySchema` применяет `db/05_trigger.sql` и `db/10_web_accounts.sql` на учебной копии и обновляет права роли. `-Action Stop` останавливает только этот кластер, не основную службу PostgreSQL. Не останавливайте его, пока запущен Spring Boot. Служба Windows и автозагрузка не создаются.

## Вариант B. Другой компьютер, Docker Compose

Нужны Docker с Compose и возможность скачать официальный образ PostgreSQL 18. Поднимается **пустая** база со всеми 9 таблицами статистики, внешними ключами, представлениями, функцией, триггером и таблицей учётных записей приложения. Снимок реальных игроков не публикуется. Команды для PowerShell (на машине должен быть Python 3; иначе задайте два разных длинных случайных пароля другим безопасным способом):

```powershell
# Эти два значения нужны только при первом создании тома.
# Храните их в менеджере паролей; при повторном запуске используйте те же значения.
$env:COURSEWORK_PG_ADMIN_PASSWORD = python -c "import secrets;print(secrets.token_urlsafe(32))"
$env:COURSEWORK_APP_PASSWORD = python -c "import secrets;print(secrets.token_urlsafe(32))"
docker compose -f scripts/portable/compose.yaml up -d --wait
$env:DB_URL='jdbc:postgresql://127.0.0.1:55433/deadlock_coursework'
$env:DB_USERNAME='coursework_app'
$env:DB_PASSWORD=$env:COURSEWORK_APP_PASSWORD
```

Том Docker изолирован от варианта A; порт снаружи доступен только на localhost. SQL инициализируется только на новом томе. Изменение переменной окружения не меняет пароль в уже существующей БД. Не передавайте преподавателю исходный дамп, пароли, .env и локальные данные. При наличии доступа к Deadlock API наполняйте базу реальным импортёром приложения (см. основной README).

Для полностью офлайн-демонстрации без настоящих игроков можно вручную заполнить пустую схему одним **вымышленным** матчем: 12 героев, 12 игроков и записи во всех доменных таблицах. Не выполняйте при использовании реальной статистики или одновременно с импортом; учебные числа нельзя представлять как реальные.

```powershell
docker compose -f scripts/portable/compose.yaml exec -T database psql -X -v ON_ERROR_STOP=1 -U coursework_local_admin -d deadlock_coursework -f /course-db/90_demo.sql
# Только после завершения показа и остановки JAR
docker compose -f scripts/portable/compose.yaml stop
```

Для передачи проекта используйте DDL из каталога `db/` и инструкцию выше. В Compose нет фиксированных паролей, дампа, условно «известного» администратора веб-приложения или данных личной Windows-сессии.

### Обновление существующего учебного тома Compose

Для нового тома инициализация полностью автоматическая. Если том был создан по старой версии, остановите JAR, сделайте резервную копию учебного тома и выполните под администратором этого стенда

```powershell
docker compose -f scripts/portable/compose.yaml exec -T database psql -X -v ON_ERROR_STOP=1 -U coursework_local_admin -d deadlock_coursework -f /course-db/05_trigger.sql -f /course-db/10_web_accounts.sql -c "GRANT SELECT, INSERT, DELETE, UPDATE (password_hash, session_version) ON public.web_accounts TO coursework_app"
```

Новые проверки уровня и слота применяются при записи. Миграция не исправляет старые строки автоматически.
