# Отчёт по отладке

## Пошаговое выполнение

Точка останова устанавливается в `MessageService.getLatestMessagesOptimized()`.
Через Step Into и Step Over прослеживается цепочка
`MessageController → MessageService → MessageRepository`. Оптимизированный
метод репозитория использует `@EntityGraph(attributePaths = "author")`, поэтому
сообщения и авторы загружаются одним запросом.

## Variables и Watches

Для сравнения точка останова устанавливается в
`getLatestMessagesNPlus1()`. В Watches добавлены выражения:

- `message.getId()`;
- `message.getContent()`;
- `message.getAuthor().getClass().getName()`;
- `message.getAuthor().getUsername()`.

В неоптимизированном сценарии `author` представлен Hibernate-прокси. Обращение
к `username` инициирует отдельный запрос для автора, что и создаёт N+1.
Условие дополнительной точки останова: `message.getId() == 5`.

## LazyInitializationException

Метод `MessageService.getMessageToFail(id)` намеренно возвращает сущность с
ленивой ссылкой на автора. На точке останова перед выходом из метода выражение
`message.getAuthor().getUsername()` успешно вычисляется, пока транзакция
открыта. Если обратиться к тому же полю после выхода из транзакции, Hibernate
не сможет инициализировать прокси и выбросит `LazyInitializationException`.
Рабочий HTTP-контракт использует DTO `MessageResponse`, поэтому сущности и
ленивые прокси наружу не передаются.
