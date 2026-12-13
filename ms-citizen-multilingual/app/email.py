"""Small SMTP adapter used by the citizen notification flows.

The adapter deliberately uses Python's standard library so the service does
not need another runtime dependency. It never logs the destination or the OTP.
"""

from email.message import EmailMessage
from email.utils import formataddr
import smtplib
import ssl

from .config import Settings


class EmailDeliveryError(RuntimeError):
    """Raised when an e-mail cannot be handed to the configured SMTP server."""


class SmtpEmailSender:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings

    @property
    def configured(self) -> bool:
        return bool(self.settings.smtp_host and self.settings.smtp_from_email)

    def send_verification_code(self, destination: str, code: str, ttl_seconds: int) -> None:
        self._send(
            destination,
            "Code de vérification — Maroc Smart Health Nation",
            (
                "Bonjour,\n\n"
                f"Votre code de vérification pour le désabonnement aux alertes est : {code}\n\n"
                f"Ce code est valable {ttl_seconds // 60} minutes. "
                "Si vous n'êtes pas à l'origine de cette demande, ignorez ce message.\n\n"
                "Maroc Smart Health Nation"
            ),
        )

    def send_alert(self, destination: str, title: str, message: str) -> None:
        self._send(
            destination,
            title,
            f"Bonjour,\n\n{message}\n\nMaroc Smart Health Nation",
        )

    def _send(self, destination: str, subject: str, body: str) -> None:
        if not self.configured:
            raise EmailDeliveryError("SMTP is not configured")

        email = EmailMessage()
        email["From"] = formataddr((self.settings.smtp_from_name, self.settings.smtp_from_email or ""))
        email["To"] = destination
        email["Subject"] = subject
        email.set_content(body)

        try:
            if self.settings.smtp_use_ssl:
                with smtplib.SMTP_SSL(
                    self.settings.smtp_host,
                    self.settings.smtp_port,
                    timeout=self.settings.smtp_timeout_seconds,
                    context=ssl.create_default_context(),
                ) as smtp:
                    self._authenticate_and_send(smtp, email)
                return

            with smtplib.SMTP(
                self.settings.smtp_host,
                self.settings.smtp_port,
                timeout=self.settings.smtp_timeout_seconds,
            ) as smtp:
                smtp.ehlo()
                if self.settings.smtp_use_tls:
                    smtp.starttls(context=ssl.create_default_context())
                    smtp.ehlo()
                self._authenticate_and_send(smtp, email)
        except (OSError, smtplib.SMTPException) as exc:
            raise EmailDeliveryError("SMTP delivery failed") from exc

    def _authenticate_and_send(self, smtp: smtplib.SMTP, email: EmailMessage) -> None:
        if self.settings.smtp_username:
            smtp.login(self.settings.smtp_username, self.settings.smtp_password or "")
        smtp.send_message(email)
