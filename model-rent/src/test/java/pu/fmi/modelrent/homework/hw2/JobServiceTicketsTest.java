package pu.fmi.modelrent.homework.hw2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pu.fmi.modelrent.exception.ModelRentException;
import pu.fmi.modelrent.external.BillingService;
import pu.fmi.modelrent.external.NotificationService;
import pu.fmi.modelrent.external.PaymentDeclinedException;
import pu.fmi.modelrent.model.Client;
import pu.fmi.modelrent.model.Job;
import pu.fmi.modelrent.model.enums.JobStatus;
import pu.fmi.modelrent.model.enums.Role;
import pu.fmi.modelrent.repository.ModelRepository;
import pu.fmi.modelrent.service.JobService;
import pu.fmi.modelrent.service.PriceCalculator;

/**
 * Домашна работа 2: Поддръжката на ModelRent.
 *
 * <p>Банката и имейл сървърът са mock обекти. ModelRepository и PriceCalculator са истински,
 * защото са бързи и винаги връщат един и същ резултат.
 */
@ExtendWith(MockitoExtension.class)
class JobServiceTicketsTest {

  @Mock private NotificationService notificationService;
  @Mock private BillingService billingService;

  private JobService jobService;

  @BeforeEach
  void setUp() {
    jobService =
        new JobService(
            new ModelRepository(), new PriceCalculator(), notificationService, billingService);
  }

  private Job submitAndStartJob(Client client, String modelName, long tokens) {
    Job job = jobService.submitJob(client, modelName, tokens);
    return jobService.startJob(job.getId());
  }

  // ==================== Част 1. Тестът, на който никой не вярва ====================

  // 1а. При пускането падна 1 от 50 опита със съобщение "Payment declined", а един опит отнема
  //     около 3,5 секунди. Тестът е бавен, защото ползва истинските услуги: BillingService чака
  //     1,5 секунди за банката, а NotificationService още 2 секунди за имейла. Понякога пада,
  //     защото BillingService отказва на случаен принцип около 1 от 10 плащания, така че
  //     резултатът зависи от късмета, а не от кода на JobService.

  // 1б.
  @Test
  void completeJobChargesClientAndSendsMessage() {
    // Arrange
    Client ana = new Client("Ана", Role.STUDENT);
    Job job = submitAndStartJob(ana, "maritsa-small-1", 10_000);

    // Act
    jobService.completeJob(job.getId());

    // Assert
    assertThat(job.getStatus()).isEqualTo(JobStatus.COMPLETED);
    assertThat(job.getModel().isBusy()).isFalse();
    assertThat(ana.getUsedTokensThisMonth()).isEqualTo(10_000);

    assertThat(job.getPrice()).isEqualByComparingTo("0.50");
    verify(billingService, times(1)).charge(ana, job.getPrice());
    verify(notificationService).send(ana, "Job #1 completed");
  }

  // ==================== Част 2. Пощенската кутия: основателно или не? ====================

  // Тикет #101: НЕОСНОВАТЕЛНО - задачата е RUNNING и моделът е зает, но токени не са изразходвани.
  @Test
  void declinedPaymentDoesNotUseTokens() {
    // Arrange
    Client ana = spy(new Client("Ана", Role.STUDENT));
    Job job = submitAndStartJob(ana, "maritsa-small-1", 10_000);
    doThrow(new PaymentDeclinedException("Card declined"))
        .when(billingService)
        .charge(ana, job.getPrice());

    // Act + Assert
    assertThatThrownBy(() -> jobService.completeJob(job.getId()))
        .isExactlyInstanceOf(ModelRentException.class)
        .hasMessage("Payment declined");

    // за това Ана е права
    assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
    assertThat(job.getModel().isBusy()).isTrue();

    // за токените не е права
    verify(ana, never()).addUsedTokens(anyLong());
    assertThat(ana.getUsedTokensThisMonth()).isZero();

    // имейл не е изпратен
    verifyNoInteractions(notificationService);
  }

  // Тикет #102: НЕОСНОВАТЕЛНО - цената наистина е 0.00, но системата не е правила опит за плащане.
  @Test
  void freeJobIsNotCharged() {
    // Arrange
    Client maria = new Client("Мария", Role.PHD);
    Job job = submitAndStartJob(maria, "maritsa-small-1", 1);
    assertThat(job.getPrice()).isEqualByComparingTo("0.00");

    // Act
    jobService.completeJob(job.getId());

    // Assert
    verify(billingService, never()).charge(any(), any());
    assertThat(job.getStatus()).isEqualTo(JobStatus.COMPLETED);
    verify(notificationService).send(maria, "Job #1 completed");
  }

  // Тикет #103: НЕОСНОВАТЕЛНО - имейлът не е изпратен, но задачата е приключена и се таксува.
  @Test
  void jobIsCompletedEvenWhenEmailFails() {
    // Arrange
    Client georgi = new Client("Георги", Role.PARTNER);
    Job job = submitAndStartJob(georgi, "rodopi-large-1", 10_000);
    doThrow(new RuntimeException("SMTP server is down"))
        .when(notificationService)
        .send(georgi, "Job #1 completed");

    // Act + Assert
    assertThatCode(() -> jobService.completeJob(job.getId())).doesNotThrowAnyException();

    assertThat(job.getStatus()).isEqualTo(JobStatus.COMPLETED);
    assertThat(job.getModel().isBusy()).isFalse();
    assertThat(georgi.getUsedTokensThisMonth()).isEqualTo(10_000);

    // 10 000 / 1000 * 1.20, партньорите нямат отстъпка
    verify(billingService).charge(georgi, new BigDecimal("12.00"));
    verify(notificationService).send(georgi, "Job #1 completed");
  }

  // Тикет #104: НЕОСНОВАТЕЛНО - първото плащане е отказано, затова пари и токени са взети веднъж.
  @Test
  void secondAttemptAfterDeclinedPaymentCountsTokensOnce() {
    // Arrange
    Client ana = spy(new Client("Ана", Role.STUDENT));
    Job job = submitAndStartJob(ana, "maritsa-small-1", 10_000);
    doThrow(new PaymentDeclinedException("Card declined"))
        .doNothing()
        .when(billingService)
        .charge(ana, job.getPrice());

    // първи опит: банката отказва
    assertThatThrownBy(() -> jobService.completeJob(job.getId()))
        .isExactlyInstanceOf(ModelRentException.class)
        .hasMessage("Payment declined");

    // между двата опита нищо не е записано
    assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
    assertThat(ana.getUsedTokensThisMonth()).isZero();
    verify(ana, never()).addUsedTokens(anyLong());
    verifyNoInteractions(notificationService);

    // втори опит: банката приема
    jobService.completeJob(job.getId());

    assertThat(job.getStatus()).isEqualTo(JobStatus.COMPLETED);
    assertThat(job.getModel().isBusy()).isFalse();
    assertThat(ana.getUsedTokensThisMonth()).isEqualTo(10_000);

    // charge е извикан два пъти, но първия път е отказан, така че парите са взети само веднъж
    verify(billingService, times(2)).charge(ana, job.getPrice());
    verify(ana, times(1)).addUsedTokens(10_000);
    verify(notificationService, times(1)).send(ana, "Job #1 completed");
  }

  // Тикет #105: ОСНОВАТЕЛНО - задачата струва 0.00, но системата наистина е добавила 1 токен.
  @Test
  void freeJobStillUsesTokens() {
    // Arrange
    Client maria = new Client("Мария", Role.PHD);
    Job job = submitAndStartJob(maria, "maritsa-small-1", 1);
    assertThat(job.getPrice()).isEqualByComparingTo("0.00");
    assertThat(maria.getUsedTokensThisMonth()).isZero();

    // Act
    jobService.completeJob(job.getId());

    // Assert
    assertThat(maria.getUsedTokensThisMonth()).isEqualTo(1);
  }
}
