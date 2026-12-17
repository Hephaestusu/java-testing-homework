# Автоматизирано тестване на уеб приложения с Java

Домашни работи към курса във ФМИ, ПУ „Паисий Хилендарски“, учебна 2026/2027 г.

Проектът `model-rent` е от [хранилището на курса](https://github.com/TIvanov17/pu-fmi-automation-testing-junit-2026). Правилата на системата са описани в [model-rent/README.md](model-rent/README.md). Кодът в `src/main` не е променян.

## Домашна работа 1: JUnit 5

Тестовете са в `model-rent/src/test/java/pu/fmi/modelrent`, отбелязани с коментар „Домашна работа 1“:

- [PriceCalculatorTest](model-rent/src/test/java/pu/fmi/modelrent/service/PriceCalculatorTest.java): липсваща роля и изчисляване на цената
- [ModelRepositoryTest](model-rent/src/test/java/pu/fmi/modelrent/repository/ModelRepositoryTest.java): няма свободен SMALL модел
- [JobServiceTest](model-rent/src/test/java/pu/fmi/modelrent/service/JobServiceTest.java): надвишена квота и зает модел

## Домашна работа 2: AssertJ и Mockito

- [JobServiceTicketsTest](model-rent/src/test/java/pu/fmi/modelrent/homework/hw2/JobServiceTicketsTest.java): нов вариант на `completeJobTest` и тестове за тикети #101 до #105

## Стартиране

Необходими са JDK 17 или по-нова версия и Maven.

```
cd model-rent
mvn test
```
