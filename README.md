# Temporal Process API

Два самостоятельных Spring Boot-приложения на Java 21. Pusher отправляет
сигналы в Temporal. Pooler читает состояние, прогресс и результат выполнения.
Оба работают с любым workflow в заданном namespace.

## Запуск в IDE

Откройте каталог как Gradle-проект с JDK 21. Укажите доступную БД PostgreSQL 17
и запустите нужный класс в режиме Run. Для отдельной локальной БД используйте
`compose.yaml` и настройки ниже.

| Сервис | Класс | Swagger |
|---|---|---|
| Pusher | `dev.temporalwork.pusher.Pusher` | [Порт 5655](http://127.0.0.1:5655/swagger/index.html) |
| Pooler | `dev.temporalwork.pooler.Pooler` | [Порт 5656](http://127.0.0.1:5656/swagger/index.html) |

В Gradle доступны задачи `:pusher:bootRun` и `:pooler:bootRun`. У каждого
сервиса собственный `application.yml`. Общие параметры находятся в
`process-rest/src/main/resources/process-api.yml`. HTTP-порт можно задать
через стандартный `SERVER_PORT`.

| Настройка | Значение по умолчанию |
|---|---|
| `TEMPORAL_ADDRESS` | `127.0.0.1:7233` |
| `TEMPORAL_NAMESPACE` | `default` |
| `PROCESS_DB_URL` | `jdbc:postgresql://172.18.0.1:7678/temporal_process` |
| `PROCESS_DB_USER` | `postgres` |
| `PROCESS_DB_PASSWORD` | Пароль пользователя PostgreSQL |

Для БД из `compose.yaml` задайте в конфигурации запуска IDE
`PROCESS_DB_URL=jdbc:postgresql://127.0.0.1:55433/temporal_process`,
`PROCESS_DB_USER=process` и `PROCESS_DB_PASSWORD=process`, если не меняли
пользователя и пароль в Compose.

Flyway создаёт таблицы при первом запуске. Pusher записывает метаданные
попыток отправки и признак принятия сигнала. Pooler сохраняет последнее
наблюдаемое состояние выполнения. Тела сигналов, прогресс и результаты
остаются в Temporal. Если запись метаданных не удалась, сервис пишет
предупреждение и возвращает ответ Temporal.

### База с уже созданными таблицами

Если таблицы и индексы были созданы вручную и совпадают с
`V1__process_metadata.sql`, Flyway может зарегистрировать их как базовую
версию. Для одного запуска задайте в IDE
`SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` и
`SPRING_FLYWAY_BASELINE_VERSION=1`. После успешного запуска удалите эти
переменные. Pusher и Pooler используют общую таблицу
`process_flyway_schema_history`. Для новой пустой БД достаточно обычного запуска.

## HTTP API

| Метод | Путь | Назначение |
|---|---|---|
| POST | `/proc/{workflow_id}/push` | Сигнал с полем `signal_name` и необязательным `payload` |
| GET | `/proc/{workflow_id}/status` | Статус и время выполнения |
| GET | `/proc/{workflow_id}/progress` | Запрос `get_progress` к workflow, которое его поддерживает |
| GET | `/proc/{workflow_id}/result?wait=5` | Результат с ожиданием до пяти секунд |

При запросе результата без `wait` для активного выполнения возвращается
его текущее состояние. Форматы ошибок Temporal сохранены для существующих
клиентов. Спецификация OpenAPI доступна на `/v3/api-docs` каждого сервиса.
Readiness по адресу `/actuator/health/readiness` проверяет PostgreSQL и Temporal.
