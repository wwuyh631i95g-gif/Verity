import { existsSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

// Читаем локальный .env. Сам файл .env исключён из Git через .gitignore.
const envPath = resolve(process.cwd(), ".env");
if (existsSync(envPath)) {
  for (const rawLine of readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;
    const separator = line.indexOf("=");
    if (separator < 1) continue;
    const key = line.slice(0, separator).trim();
    const value = line.slice(separator + 1).trim();
    if (key && process.env[key] === undefined) process.env[key] = value;
  }
}

const token = process.env.BOT_TOKEN?.trim();
if (!token || token === "PASTE_NEW_TOKEN_HERE") {
  console.error("Не найден BOT_TOKEN. Создай локальный файл .env по инструкции README_RU.md.");
  process.exit(1);
}

const apiBase = `https://api.telegram.org/bot${token}`;

async function telegram(method, body = {}) {
  const response = await fetch(`${apiBase}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body)
  });

  const data = await response.json().catch(() => null);
  if (!response.ok || !data?.ok) {
    const description = data?.description || `HTTP ${response.status}`;
    throw new Error(`${method}: ${description}`);
  }
  return data.result;
}

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function sendText(chatId, text) {
  await telegram("sendMessage", {
    chat_id: chatId,
    text,
    disable_web_page_preview: true
  });
}

async function handleMessage(message) {
  if (!message?.chat?.id || typeof message.text !== "string") return;

  const chatId = message.chat.id;
  const command = message.text.trim().split(/\s+/)[0].split("@")[0].toLowerCase();

  if (command === "/start") {
    await sendText(
      chatId,
      "Привет! Это Verity Pay — общий магазин дополнений для проектов Verity.\n\n" +
      "Сейчас бот работает только в демонстрационном режиме: реальные платежи и выдача покупок отключены. " +
      "Ничего оплачивать не нужно.\n\n" +
      "Команды:\n/catalog — посмотреть статус каталога\n/paysupport — помощь по оплатам\n/help — справка"
    );
    return;
  }

  if (command === "/catalog") {
    await sendText(
      chatId,
      "Каталог Verity готовится. Это пока демонстрация, поэтому доступных товаров и кнопок оплаты ещё нет."
    );
    return;
  }

  if (command === "/paysupport") {
    await sendText(
      chatId,
      "Платежи пока отключены и бот не принимает деньги. Не отправляйте сюда банковские данные, пароли, токены или коды подтверждения."
    );
    return;
  }

  if (command === "/help") {
    await sendText(
      chatId,
      "Verity Pay — демонстрационный бот. Сейчас он проверяет только связь с Telegram. " +
      "Покупки, платежи, промокоды и разблокировка функций ещё не реализованы."
    );
    return;
  }

  await sendText(chatId, "Бот Verity Pay пока находится в разработке. Напиши /help.");
}

async function main() {
  const me = await telegram("getMe");
  console.log(`Бот запущен: @${me.username}. Токен не выводится в журнал.`);

  await telegram("setMyCommands", {
    commands: [
      { command: "start", description: "Начать работу" },
      { command: "catalog", description: "Статус каталога" },
      { command: "paysupport", description: "Помощь по оплатам" },
      { command: "help", description: "Справка" }
    ]
  });

  let offset = 0;
  while (true) {
    try {
      const updates = await telegram("getUpdates", {
        offset,
        timeout: 25,
        allowed_updates: ["message"]
      });

      for (const update of updates) {
        offset = update.update_id + 1;
        try {
          await handleMessage(update.message);
        } catch (error) {
          console.error("Не удалось обработать сообщение:", error.message);
        }
      }
    } catch (error) {
      console.error("Временная ошибка Telegram API:", error.message);
      await wait(3000);
    }
  }
}

main().catch((error) => {
  console.error("Бот не смог запуститься:", error.message);
  process.exit(1);
});
