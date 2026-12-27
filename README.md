# Deadlock

практики 1-5 по котлину. взяли нашу лабу по бд и написали к ней бэк на Java + Spring Boot.

можно посмотреть, кто за кого играл, что покупал по ходу катки и в каком порядке качал способности. матчи подтягиваются с [Deadlock API](https://deadlock-api.com/).

## как запустить

нужны JDK 17+, PostgreSQL 18 и Maven. если стоит IntelliJ IDEA, можно использовать Maven из неё.

открываешь PowerShell в папке проекта и запускаешь

```powershell
.\scripts\test-portable-db.ps1 -Mode Demo
```

пароль придумываешь при запуске, минимум 12 символов. логин `admin@coursework.invalid`.

статистика будет на http://127.0.0.1:18080/

в демо один тестовый матч 6 на 6. когда останавливаешь приложение через Ctrl+C, временная база удаляется.

если хочешь загрузить реальные матчи и сохранить их, [вот как это сделать](docs/database.md).

## тесты

```powershell
.\scripts\test-portable-db.ps1 -Mode Verify
```

[запросы для Postman](examples/) / [API](docs/api.md) / [диаграмма классов](docs/model.png)
