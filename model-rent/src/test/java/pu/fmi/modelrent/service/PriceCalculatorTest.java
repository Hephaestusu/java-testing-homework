package pu.fmi.modelrent.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pu.fmi.modelrent.exception.ModelRentException;
import pu.fmi.modelrent.model.AiModel;
import pu.fmi.modelrent.model.enums.ModelSize;
import pu.fmi.modelrent.model.enums.Role;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

public class PriceCalculatorTest {

    private AiModel model;
    private PriceCalculator priceCalculator;

    @BeforeEach
    void setUp(){
        model = new AiModel(
                "trakia-medium-1",
                    ModelSize.MEDIUM,
                    new BigDecimal("0.40")
        );

        priceCalculator = new PriceCalculator();
    }

    @Test
    void testThatPartnerHaveNoDiscount(){
        BigDecimal calculatedPrice =
                priceCalculator.calculate(
                        model,
                        10_000,
                        Role.PARTNER
                );

        assertEquals(4.00, calculatedPrice.doubleValue());
    }

    @Test
    void testThatStudentsHaveDiscount(){
        BigDecimal calculatedPrice =
                priceCalculator.calculate(
                        model,
                        10_000,
                        Role.STUDENT
                );

        BigDecimal expectedPrice = new BigDecimal("2.00");

        assertEquals(0, expectedPrice.compareTo(calculatedPrice));
    }

    @Test
    void testThatTeacherHaveDiscount(){
        BigDecimal calculatedPrice =
                priceCalculator.calculate(
                        model,
                        10_000,
                        Role.TEACHER
                );

        BigDecimal expectedPrice = new BigDecimal("3.20");

        assertEquals(0, expectedPrice.compareTo(calculatedPrice));
    }

    @Test
    void testThatPhdHaveDiscount(){
        BigDecimal calculatedPrice =
                priceCalculator.calculate(
                        model,
                        10_000,
                        Role.PHD
                );

        BigDecimal expectedPrice = new BigDecimal("2.80");

        assertEquals(0, expectedPrice.compareTo(calculatedPrice));
    }

    @Test
    @DisplayName("Тестваме, че хвърля грешка, ако модела е null")
    void testThatAiModelIsRequired(){

        ModelRentException exception = assertThrows(ModelRentException.class,
                () -> priceCalculator.calculate(
                null,
                10_000,
                Role.PHD)
        );

        assertEquals("Model is required", exception.getMessage());
    }

    // Домашна работа 1, тест 1
    @Test
    @DisplayName("Хвърля грешка, ако ролята на клиента липсва")
    void testThatRoleIsRequired(){

        ModelRentException exception = assertThrows(ModelRentException.class,
                () -> priceCalculator.calculate(
                        model,
                        10_000,
                        null)
        );

        assertEquals("Role is required", exception.getMessage());
    }

    // Домашна работа 1, тест 2
    // Модел trakia-medium-1: 0.40 за 1000 токена.
    // Цена = токени / 1000 * 0.40, минус отстъпката за ролята,
    // над 1 000 000 токена още -10%, закръгляне до 2 знака (HALF_UP).
    @ParameterizedTest
    @DisplayName("Изчислява цената според ролята и броя токени")
    @CsvSource({
            // 2000 * 0.40 = 800.00; -50% = 400.00; над 1 000 000 -> -10% = 360.00
            "STUDENT, 2000000, 360.00",
            // 1000 * 0.40 = 400.00; без отстъпка; точно 1 000 000 -> без отстъпка за обем
            "PARTNER, 1000000, 400.00",
            // 1000.001 * 0.40 = 400.0004; над 1 000 000 -> -10% = 360.00036 -> 360.00
            "PARTNER, 1000001, 360.00",
            // 1500 * 0.40 = 600.00; -30% = 420.00; над 1 000 000 -> -10% = 378.00
            "PHD,     1500000, 378.00",
            // 12.345 * 0.40 = 4.938; -20% = 3.9504 -> 3.95
            "TEACHER, 12345,   3.95"
    })
    void testThatPriceIsCalculatedForRoleAndTokens(Role role, long tokens, String expected){
        BigDecimal expectedPrice = new BigDecimal(expected);

        BigDecimal calculatedPrice =
                priceCalculator.calculate(
                        model,
                        tokens,
                        role
                );

        assertEquals(0, expectedPrice.compareTo(calculatedPrice));
    }
}
