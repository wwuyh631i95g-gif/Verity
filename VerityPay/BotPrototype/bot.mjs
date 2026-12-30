import { existsSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

// Локальный .env содержит секрет и исключён из Git через .gitignore.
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

const previewProducts = {
  livingdesk_season_pack: {
    title: "Живой стол — сезонные наборы",
    description: "Дополнительные оригинальные сезонные темы и визуальные эффекты."
  },
  livingdesk_pet_pack: {
    title: "Живой стол — дополнительные питомцы",
    description: "Дополнительные оригинальные варианты питомцев и их оформления."
  },
  livingdesk_dock_themes: {
    title: "Живой стол — темы стеклянного дока",
    description: "Дополнительные цветовые и визуальные темы для дока."
  }
};

async function handleMessage(message) {
  if (!message?.chat?.id || typeof message.text !== "string") return;

  const chatId = message.chat.id;
  const text = message.text.trim();
  const parts = text.split(/\s+/);
  const command = (parts[0] || "").split("@")[0].toLowerCase();
  const startPayload = parts[1] || "";

  if (command === "/start") {
    const product = previewProducts[startPayload];
    if (product) {
      await sendText(
        chatId,
        `🛍 ${product.title}\n\n${product.description}\n\n` +
        "Приложение: LivingDesk / Живой стол.\n\n" +
        "Статус: предварительная карточка товара. Оплата Telegram Stars и выдача покупки пока выключены. " +
        "Не отправляй деньги и не присылай коды. Когда платёжный сервер и правила распространения будут проверены, карточка сможет перейти к настоящей оплате."
      );
      return;
    }

    await sendText(
      chatId,
      "Привет! Это Verity Pay — общий каталог дополнений для приложений Verity.\n\n" +
      "Сейчас бот работает в предварительном режиме: он показывает карточки товаров, но не принимает оплату и не выдаёт покупки.\n\n" +
      "Команды:\n/catalog — каталог подключённых карточек\n/paysupport — помощь\n/terms — условия предварительного режима\n/help — справка"
    );
    return;
  }

  if (command === "/catalog") {
    await sendText(
      chatId,
      "КАРТОЧКИ VERITY PAY\n\n" +
      "Живой стол / LivingDesk:\n" +
      "• Сезонные наборы — доступна карточка предварительного просмотра\n" +
      "• Дополнительные питомцы — доступна карточка предварительного просмотра\n" +
      "• Темы стеклянного дока — доступна карточка предварительного просмотра\n\n" +
      "Остальные проекты подключаются отдельно. Список из 30 проектов — это план работ, а не список уже продаваемых товаров.\n\n" +
      "Оплата и выдача покупок пока выключены."
    );
    return;
  }

  if (command === "/paysupport") {
    await sendText(
      chatId,
      "Поддержка Verity Pay\n\n" +
      "Сейчас платежи отключены, поэтому бот не списывает Stars и не выдаёт покупки. " +
      "Не присылай сюда пароли, токены, банковские данные или коды подтверждения.\n\n" +
      "Для вопросов по проекту используй README в репозитории Verity."
    );
    return;
  }

  if (command === "/terms") {
    await sendText(
      chatId,
      "Условия предварительного режима Verity Pay\n\n" +
      "1. Бот показывает только описания тестовых карточек товаров.\n" +
      "2. Оплата, продажа, выдача кодов и разблокировка функций выключены.\n" +
      "3. Не отправляй деньги и не передавай секреты бота.\n" +
      "4. Переход к реальным продажам возможен только после проверки правил платформ, поддержки и возвратов, а также надлежащего оформления владельца продаж законным взрослым представителем."
    );
    return;
  }

  if (command === "/help") {
    await sendText(
      chatId,
      "Verity Pay — бот предварительного каталога.\n\n" +
      "/start — главное меню\n/catalog — карточки товаров\n/paysupport — поддержка\n/terms — условия\n/help — эта справка\n\n" +
      "Сейчас бот не принимает платежи и не разблокирует платные функции."
    );
    return;
  }

  await sendText(chatId, "Команда не распознана. Напиши /help.");
}

async function main() {
  const me = await telegram("getMe");
  console.log(`Бот запущен: @${me.username}. Токен не выводится в журнал.`);

  await telegram("setMyCommands", {
    commands: [
      { command: "start", description: "Начать работу" },
      { command: "catalog", description: "Посмотреть каталог" },
      { command: "paysupport", description: "Помощь" },
      { command: "terms", description: "Условия предварительного режима" },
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
