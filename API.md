# REST API: Deadlock Statistics

Локальный адрес: `http://127.0.0.1:18080`. Все JSON-запросы с телом используют `Content-Type: application/json`. Игрок Deadlock и пользователь приложения — разные сущности, пароли и хеши не выдаются по API.

## Сессия

1. `GET /api/auth/csrf` → 200, поля `header` и `token`. Сохраните cookie сессии.
2. `POST /api/auth/login`, с cookie и полученным заголовком CSRF, тело `{"email":"<локальный email>","password":"<локальный пароль>"}`. Успех → 200, поля `email` и `roles`. Идентификатор сессии обновляется.
3. С той же сессией снова получите CSRF: после входа токен обновляется. `GET /api/auth/me` возвращает имя и роли.
4. `POST /api/auth/logout` с токеном и cookie → 204; сессия становится недействительной.

Без входа чтение статистики → 401. Чтение игровых данных доступно USER и ADMIN; изменение только ADMIN с токеном. Недостаточная роль или отсутствующий CSRF → 403. Для ручной проверки откройте активную коллекцию `Deadlock-Desktop-Single` по [инструкции Postman](examples/POSTMAN-DESKTOP.md). Пароль берётся из локального Vault.

## CRUD данных

Все пути ниже имеют префикс `/api`.

| Ресурс | Идентификатор в пути | DTO в `rest/dto` |
|---|---|---|
| /matches | matchId | GameMatchDto |
| /players | accountId | PlayerDto |
| /heroes | heroId | HeroDto |
| /abilities | abilityId | AbilityDto |
| /items | itemId | ItemDto |
| /match-players | participantId, назначается БД | MatchPlayerDto |
| /item-purchases | participantId:eventNo | ItemPurchaseDto |
| /ability-upgrades | participantId:eventNo | AbilityUpgradeDto |
| /player-snapshots | participantId:timeStampS | PlayerSnapshotDto |

- `GET /api/<ресурс>?page=0&size=20` → 200, `content, page, size, totalElements, totalPages`. Размер страницы 1–100.
- `GET /api/<ресурс>/<id>` → 200 или 404.
- `POST /api/<ресурс>` → 201 с созданной записью и заголовком Location.
- `PUT /api/<ресурс>/<id>` → 200 с обновлённой записью; ключ из тела должен совпадать с путём, кроме необязательного ключа, генерируемого БД.
- `DELETE /api/<ресурс>/<id>` → 204 или 404. Ошибка данных → 400, нарушение ограничения целостности или повтор идентификатора → 409.
- Пример тела POST `/api/players`: `{"accountId":90000000}`; используйте свободный учебный идентификатор. Не меняйте реальные записи для демонстрации CRUD.

`GET /api/heroes/search?name=1973500087` ищет по имени (этот суффикс добавляет шаг 4 учебного сценария Postman); `GET /api/match-players/by-match/<matchId>` показывает состав; `GET /api/stats/overview` выдаёт `matches, players, participants, mostPlayedHeroes` и число побед для каждого героя в сводке.

## Управление аккаунтами

Все операции с `/api/accounts` доступны только ADMIN. Для POST, PUT, DELETE требуется действующий CSRF. В ответе на чтение отдельной записи только `email` и `role`. Игровые аккаунты на `/api/players` не меняются.

| Запрос | Результат |
|---|---|
| GET /api/accounts?page=0&size=10 | 200, страница аккаунтов |
| GET /api/accounts/{email} | 200, отдельная запись или 404 |
| POST /api/accounts | JSON с email и password создаёт USER, 201 и Location. Дубликат даёт 409 |
| PUT /api/accounts/{email} | JSON с полем password заменяет пароль USER, 200 |
| DELETE /api/accounts/{email} | Удаляет USER, 204 |

Администратор задаётся при запуске. Создать ADMIN через API нельзя. Смена пароля и удаление ADMIN через эти маршруты возвращают 403. После изменения пароля или удаления читателя его предыдущая сессия получает 401 при следующем защищённом запросе. Пароль должен содержать не менее 12 символов и занимать до 72 байт UTF-8. Для демонстрации подойдёт адрес `reader@coursework.invalid`.

## Проверка входных данных

Некорректное смещение страницы (page × size больше 2147483647), отрицательные playerSlot и level возвращают 400. PostgreSQL отклоняет несовместимые ссылки на героя и способность, а также покупку или продажу после конца матча. При сокращении матча и переносе участия эти ограничения сохраняются. Ответ при конфликте данных — 409.
