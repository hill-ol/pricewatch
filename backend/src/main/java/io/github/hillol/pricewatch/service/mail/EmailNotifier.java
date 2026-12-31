package io.github.hillol.pricewatch.service.mail;

import io.github.hillol.pricewatch.model.WatchedItem;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailNotifier implements Notifier {

  private final JavaMailSender mailSender;
  private final String fromEmail;

  public EmailNotifier(
      JavaMailSender mailSender,
      @Value("${spring.mail.username}") String fromEmail) {
    this.mailSender = mailSender;
    this.fromEmail = fromEmail;
  }

  @Override
  public void sendPriceDrop(String to, WatchedItem item, BigDecimal newPrice) {
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(fromEmail);
    message.setTo(to);
    message.setSubject("Price drop: " + item.getName());
    boolean withCode = item.getBestCode() != null
        && item.getBestCodePrice() != null
        && item.getBestCodePrice().compareTo(newPrice) == 0;
    message.setText(
        item.getName() + " dropped to $" + newPrice
            + (withCode ? " with code " + item.getBestCode() : "")
            + ", below your target of $" + item.getTargetPrice() + ".\n\n"
            + (withCode ? "Enter " + item.getBestCode() + " at checkout.\n\n" : "")
            + item.getProductUrl());
    mailSender.send(message);
  }
}