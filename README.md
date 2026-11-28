# Media Portal CMS

**Группа:** BHEMBD-25  
**Студент:** Арсений Паниклов

Итоговый проект по Java: backend системы управления мультиформатным контентом
для медиа-портала.

## Возможности

- CRUD для статей, видео и подкастов;
- регистрация редакторов и HTTP Basic-аутентификация;
- публичное чтение контента и защищённое управление;
- PostgreSQL для пользователей и контента;
- Redis Sorted Set для рейтинга популярности;
- атомарный счётчик просмотров;
- пагинация каталога и Redis-кэш DTO карточек с TTL;
- Docker Compose для приложения, PostgreSQL и Redis;
- OpenAPI-описание API.

## Модель контента

- `ARTICLE`: заголовок, текст, автор, дата публикации;
- `VIDEO`: заголовок, URL и длительность;
- `PODCAST`: заголовок, URL аудио и список эпизодов.

Общие поля хранятся в таблице `contents`; тип задаётся значением
`ARTICLE`, `VIDEO` или `PODCAST`.

## Запуск

```powershell
Copy-Item .env.example .env
docker compose up --build -d
docker compose logs -f app
```

API доступно по адресу `http://localhost:8080/api`.

Документация: `http://localhost:8080/api/openapi.yaml`.

## Сценарий использования

Регистрация редактора:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/register `
  -H "Content-Type: application/json" `
  -d '{"email":"editor@example.com","password":"strong-password"}'
```

Создание статьи:

```powershell
curl.exe -u editor@example.com:strong-password `
  -X POST http://localhost:8080/api/contents `
  -H "Content-Type: application/json" `
  -d '{"type":"ARTICLE","title":"Первая статья","body":"Текст","author":"Арсений Паниклов","publishedAt":"2026-11-14T12:00:00Z"}'
```

Публичное чтение и фиксация просмотра:

```powershell
curl.exe http://localhost:8080/api/contents/1/view
```

Топ контента по просмотрам:

```powershell
curl.exe "http://localhost:8080/api/analytics/top?limit=10"
```

Другие операции:

```text
GET    /api/contents?page=0&size=20
GET    /api/contents/{id}
PUT    /api/contents/{id}      (Basic Auth)
DELETE /api/contents/{id}      (Basic Auth)
```

Каталог возвращает `items`, `page`, `size`, `totalElements` и `totalPages`.
Нумерация страниц начинается с нуля, размер страницы от 1 до 100. Карточки
отсортированы по ID. При ошибках в полях API возвращает 400 с именами полей,
а при конфликте уникальности (например, повторной регистрации) — 409.

## Redis

Каждый запрос `GET /api/contents/{id}/view` увеличивает оценку элемента в
Sorted Set `content:views` и общий счётчик `analytics:views:total`. Рейтинг
выбирается через `ZREVRANGE`. При сбое Redis карточки читаются из PostgreSQL,
а ошибки кэша и счётчика попадают в журнал. Просмотр возвращает карточку,
даже если счётчик недоступен. Рейтинг в этом случае отвечает 503 с
`Retry-After`.

Кэш хранит JSON DTO на 60 секунд. В ключ входят ID и версия записи из
PostgreSQL. Запись кэша выполняется после фиксации изменений в PostgreSQL.
Создание прогревает только новую карточку, изменение записывает новую версию,
а удаление исключает карточку из выдачи. Если Redis был недоступен во время
изменения, после восстановления старая версия ключа больше не используется.
Существующие карточки без версии читаются из PostgreSQL и получают версию
при первом обновлении. При стандартном `JPA_DDL_AUTO=update` Hibernate
добавляет к таблице `contents` nullable-столбец `cache_revision`.

Редакторы используют общую очередь контента. Для разграничения прав в
публикуемой системе стоит назначать роль редактора отдельно от регистрации
и проверять владельца карточки при изменении и удалении.

## Проверка

```powershell
.\gradlew.bat clean test
.\gradlew.bat build
docker compose config
```

Остановка:

```powershell
docker compose down
```
