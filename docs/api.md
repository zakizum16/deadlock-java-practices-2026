# API

все пути начинаются с `http://127.0.0.1:18080/api`. тела запросов и ответов в JSON.

## вход

1. `GET /auth/csrf` возвращает имя заголовка `header` и его значение `token`. сохрани cookie сессии.
2. `POST /auth/login` принимает `email` и `password`. передай cookie и заголовок из первого запроса.
3. после входа обнови cookie и снова выполни `GET /auth/csrf`. для POST, PUT и DELETE нужен новый токен.

проверить текущего пользователя можно через `GET /auth/me`, выйти через `POST /auth/logout`. в [Postman](../examples/) запросы уже настроены.

## матчи и игроки

USER может читать данные, ADMIN ещё и менять их.

| путь | id |
| --- | --- |
| /matches | matchId |
| /players | accountId |
| /heroes | heroId |
| /abilities | abilityId |
| /items | itemId |
| /match-players | participantId, назначается базой |
| /item-purchases | participantId:eventNo |
| /ability-upgrades | participantId:eventNo |
| /player-snapshots | participantId:timeStampS |

для всех девяти таблиц запросы одинаковые. например, для героев

```http
GET    /api/heroes?page=0&size=20
POST   /api/heroes
GET    /api/heroes/811
PUT    /api/heroes/811
DELETE /api/heroes/811
```

пример тела POST и PUT

```json
{"heroId":811,"name":"Test","className":"test_hero"}
```

при PUT id в теле должен совпадать с id в пути. для участника матча можно опустить participantId. нумерация страниц с нуля, size от 1 до 100. записи лежат в `content`, общее количество в `totalElements`.

## что можно посмотреть

- `GET /stats/overview` — количество матчей, игроков и участий, 10 самых популярных героев и число побед.
- `GET /heroes/search?name=Silver` — поиск по части имени без учёта регистра.
- `GET /match-players/by-match/600000000000001` — состав матча из демо.
- `GET /stats/matches/600000000000001` — обе команды с именами игроков, героями, убийствами, смертями, ассистами и душами.
- `GET /stats/participants/{participantId}/events` — покупки и улучшения по времени. возьми participantId из состава матча.

## аккаунты

`/accounts` доступен только ADMIN. это пользователи сайта, игровые данные лежат в `/players`.

- `GET /accounts` и `GET /accounts/{email}` возвращают почту и роль.
- `POST /accounts` создаёт USER по полям `email` и `password`.
- `PUT /accounts/{email}` меняет `password` у USER.
- `DELETE /accounts/{email}` удаляет USER.

пароль от 12 символов до 72 байт UTF-8. после смены пароля или удаления аккаунта старая сессия перестаёт работать.

## коды ответов

GET и PUT возвращают 200, POST при создании записи — 201, DELETE — 204. неверные данные дают 400, отсутствие сессии — 401, недостаточные права или ошибка CSRF — 403, отсутствующая запись — 404, конфликт в базе — 409.
