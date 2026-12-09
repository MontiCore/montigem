package gui.admin;

import kitchencompanion.Money;
import kitchencompanion.Receipt;
import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;
@Component
public class UserPaymentStatus extends UserPaymentStatusTOP {

  @Override
  public String getInvoiceAmount(Receipt receipt) {
    if (receipt.isPaidFromBalance()) {
      return Money.format(receipt.getSum() + receipt.getDebt());
    }
    return Money.format(receipt.getAmountToPay());
  }

  @Override
  public void setPaidChecked(Boolean paid) {
    Receipt r = getReceipt();
    r.setAmountPaid(0.);
    getReceipt().setConfirmed(false);
    super.setPaidChecked(paid);
  }

  @Override
  public Consumer<Void> confirm() {
    return $ -> {
      if (!getReceipt().isConfirmed() && getReceipt().isPaid()) {
        if (Money.toCents(getReceipt().getAmountPaid()) >= Money.toCents(getReceipt().getAmountToPay())) {
          double addedBalance = getReceipt().getAmountPaid() - getReceipt().getAmountToPay();
          getUser().setBalance(Money.round(getUser().getBalance() + addedBalance));
        } else if (getReceipt().getAmountPaid() == 0) {
          getReceipt().setAmountPaid(getReceipt().getAmountToPay());
        }
        getReceipt().setConfirmed(true);
      }
    };
  }

  @Override
  public Boolean canConfirm(Receipt receipt) {
    return !receipt.isConfirmed();
  }

  @Override
  public Boolean canReset(Receipt receipt) {
    return receipt.isConfirmed() && !receipt.isPaidFromBalance();
  }

  @Override
  public Consumer<Void> reset() {
    return $ -> {
      Receipt r = getReceipt();
      if (!r.isPaid() || !canReset(r)) {
        return;
      }
      if (Money.toCents(r.getAmountPaid()) >= Money.toCents(r.getAmountToPay())) {
        getUser().setBalance(Money.round(getUser().getBalance() - (r.getAmountPaid() - r.getAmountToPay())));
        setPaidChecked(false);
      }
    };
  }
}
