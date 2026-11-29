import { world, system } from "@minecraft/server";
import { ActionFormData } from "@minecraft/server-ui";

const BORya_TYPE = "mcfriend:borya";
const OWNER_KEY = "mcfriend:owner";
const MODE_KEY = "mcfriend:mode";
const STAY_KEY = "mcfriend:stay_pos";
const HUNGER_KEY = "mcfriend:hunger";
const WARN_KEY = "mcfriend:hunger_warned";
const DIMENSIONS = ["minecraft:overworld", "minecraft:nether", "minecraft:the_end"];

function safeGet(entity, key) {
  try { return entity.getDynamicProperty(key); } catch { return undefined; }
}

function ownedBorya(player) {
  for (const dimensionName of DIMENSIONS) {
    try {
      const dimension = world.getDimension(dimensionName);
      const candidates = dimension.getEntities({ type: BORya_TYPE });
      for (const entity of candidates) {
        if (safeGet(entity, OWNER_KEY) === player.name) return entity;
      }
    } catch { /* dimension may not be available in this tick */ }
  }
  return undefined;
}

function tameForPlayer(entity, player) {
  try {
    const tameable = entity.getComponent("minecraft:tameable");
    if (tameable && !tameable.isTamed) tameable.tame(player);
  } catch { /* the entity may have just unloaded */ }
  try { entity.triggerEvent("mcfriend:follow"); } catch { }
  try { entity.nameTag = "Боря"; } catch { }
  try { entity.setDynamicProperty(OWNER_KEY, player.name); } catch { }
  if (safeGet(entity, MODE_KEY) === undefined) {
    try { entity.setDynamicProperty(MODE_KEY, "follow"); } catch { }
  }
  if (safeGet(entity, HUNGER_KEY) === undefined) {
    try { entity.setDynamicProperty(HUNGER_KEY, 100); } catch { }
  }
}

function spawnBorya(player) {
  try {
    const p = player.location;
    const dimension = player.dimension;
    const entity = dimension.spawnEntity(BORya_TYPE, { x: p.x + 1.2, y: p.y, z: p.z + 1.2 });
    tameForPlayer(entity, player);
    try { entity.setDynamicProperty(HUNGER_KEY, 100); } catch { }
    player.sendMessage("§6Боря§r: Привет! Я здесь. Давай знакомиться.");
    player.sendMessage("§7Нажми на меня, чтобы открыть меню на телефоне.");
    return entity;
  } catch (error) {
    try { player.sendMessage("§cНе получилось позвать Борю. Проверь, включены ли оба пака."); } catch { }
    return undefined;
  }
}

function ensureBorya(player) {
  const existing = ownedBorya(player);
  if (existing) {
    tameForPlayer(existing, player);
    return existing;
  }
  return spawnBorya(player);
}

function randomLine() {
  const lines = [
    "Тут так интересно… Я ещё не всё рассмотрел.",
    "Я рядом. Можем просто немного погулять.",
    "Мне нравится, когда ты строишь дом. Можно посмотреть?",
    "Я услышал что-то вдали. Давай посмотрим осторожно.",
    "Я немного устал. Дай мне минутку передохнуть.",
    "Ты давно ел? Я тоже уже проголодался."
  ];
  return lines[Math.floor(Math.random() * lines.length)];
}

function showSkills(player) {
  const form = new ActionFormData()
    .title("Навыки Бори")
    .body("Перенос сложных систем ещё продолжается.\n\nВ этой первой мобильной бете доступны сопровождение, ожидание, разговоры и кормление. Шахта, добыча, дом и развитое древо навыков пока не перенесены.")
    .button("Назад");
  form.show(player).catch(() => {});
}

function showStatus(player, borya) {
  try {
    const health = borya.getComponent("minecraft:health");
    const hp = health ? Math.ceil(health.currentValue) + "/" + Math.ceil(health.effectiveMax) : "—";
    const hunger = Math.max(0, Math.min(100, Number(safeGet(borya, HUNGER_KEY) ?? 100)));
    const mode = safeGet(borya, MODE_KEY) === "stay" ? "ждёт на месте" : "идёт за тобой";
    player.sendMessage("§6Боря§r: Самочувствие: " + hp + " здоровья, сытость " + hunger + "/100. Сейчас я " + mode + ".");
  } catch {
    player.sendMessage("§6Боря§r: Я здесь, всё в порядке.");
  }
}

function takeFish(player) {
  try {
    const inventory = player.getComponent("minecraft:inventory");
    const container = inventory && inventory.container;
    if (!container) return false;
    for (let slot = 0; slot < container.size; slot++) {
      const stack = container.getItem(slot);
      if (!stack) continue;
      if (stack.typeId !== "minecraft:cod" && stack.typeId !== "minecraft:salmon") continue;
      if (stack.amount > 1) {
        stack.amount -= 1;
        container.setItem(slot, stack);
      } else {
        container.setItem(slot, undefined);
      }
      return true;
    }
  } catch { }
  return false;
}

function feedBorya(player, borya) {
  if (!takeFish(player)) {
    player.sendMessage("§6Боря§r: У тебя есть треска или лосось? Я бы перекусил.");
    return;
  }
  const hunger = Math.max(0, Math.min(100, Number(safeGet(borya, HUNGER_KEY) ?? 100)));
  try { borya.setDynamicProperty(HUNGER_KEY, Math.min(100, hunger + 45)); } catch { }
  try { borya.setDynamicProperty(WARN_KEY, false); } catch { }
  try {
    const health = borya.getComponent("minecraft:health");
    if (health) health.setCurrentValue(Math.min(health.effectiveMax, health.currentValue + 4));
  } catch { }
  player.sendMessage("§6Боря§r: Спасибо! Это было очень кстати.");
}

function setFollow(player, borya) {
  try {
    borya.triggerEvent("mcfriend:follow");
    borya.setDynamicProperty(MODE_KEY, "follow");
    borya.setDynamicProperty(STAY_KEY, undefined);
  } catch { }
  player.sendMessage("§6Боря§r: Хорошо, я иду за тобой!");
}

function setStay(player, borya) {
  try {
    borya.triggerEvent("mcfriend:stay");
    borya.setDynamicProperty(MODE_KEY, "stay");
    borya.setDynamicProperty(STAY_KEY, borya.location);
    borya.clearVelocity();
  } catch { }
  player.sendMessage("§6Боря§r: Хорошо, подожду здесь.");
}

function callToPlayer(player, borya) {
  try {
    const p = player.location;
    borya.teleport({ x: p.x + 1.0, y: p.y, z: p.z + 1.0 }, { dimension: player.dimension });
  } catch { }
  setFollow(player, borya);
  player.sendMessage("§6Боря§r: Уже рядом!");
}

function showMenu(player, borya) {
  const mode = safeGet(borya, MODE_KEY) === "stay" ? "Я жду здесь." : "Я рядом с тобой.";
  const form = new ActionFormData()
    .title("Боря")
    .body("Твой кот-друг и помощник.\n" + mode + "\n\nЧто будем делать?")
    .button("Иди за мной")
    .button("Оставайся здесь")
    .button("Позови сюда")
    .button("Покормить рыбой")
    .button("Как ты себя чувствуешь?")
    .button("Поговорить")
    .button("Навыки и умения");

  form.show(player).then((response) => {
    if (response.canceled || response.selection === undefined) return;
    const current = ownedBorya(player);
    if (!current) {
      player.sendMessage("§6Боря§r: Я потерялся. Позови меня ещё раз через новое подключение к миру.");
      return;
    }
    switch (response.selection) {
      case 0: setFollow(player, current); break;
      case 1: setStay(player, current); break;
      case 2: callToPlayer(player, current); break;
      case 3: feedBorya(player, current); break;
      case 4: showStatus(player, current); break;
      case 5: player.sendMessage("§6Боря§r: " + randomLine()); break;
      case 6: showSkills(player); break;
    }
  }).catch(() => {});
}

world.afterEvents.playerSpawn.subscribe((event) => {
  const player = event.player;
  system.runTimeout(() => ensureBorya(player), 30);
});

world.afterEvents.playerInteractWithEntity.subscribe((event) => {
  const target = event.target;
  if (!target || target.typeId !== BORya_TYPE) return;
  const player = event.player;
  const owner = safeGet(target, OWNER_KEY);
  if (owner && owner !== player.name) {
    player.sendMessage("§6Боря§r: Я уже дружу с другим игроком.");
    return;
  }
  tameForPlayer(target, player);
  system.runTimeout(() => showMenu(player, target), 2);
});

let elapsed = 0;
system.runInterval(() => {
  elapsed += 20;
  for (const player of world.getPlayers()) {
    const borya = ownedBorya(player);
    if (!borya) continue;
    try {
      if (safeGet(borya, MODE_KEY) === "stay") {
        const anchor = safeGet(borya, STAY_KEY);
        if (anchor && borya.dimension.id === player.dimension.id) {
          const dx = borya.location.x - anchor.x;
          const dy = borya.location.y - anchor.y;
          const dz = borya.location.z - anchor.z;
          if (dx * dx + dy * dy + dz * dz > 0.12) borya.teleport(anchor, { dimension: borya.dimension });
          borya.clearVelocity();
        }
      } else if (borya.dimension.id !== player.dimension.id) {
        const p = player.location;
        borya.teleport({ x: p.x + 1, y: p.y, z: p.z + 1 }, { dimension: player.dimension });
      }

      const hunger = Math.max(0, Math.min(100, Number(safeGet(borya, HUNGER_KEY) ?? 100)));
      if (elapsed % 6000 === 0 && hunger > 0) {
        borya.setDynamicProperty(HUNGER_KEY, Math.max(0, hunger - 4));
      }
      if (hunger <= 32 && !safeGet(borya, WARN_KEY)) {
        borya.setDynamicProperty(WARN_KEY, true);
        player.sendMessage("§6Боря§r: Я проголодался. Угостишь меня треской или лососем?");
      }
    } catch { /* entity may unload while its chunk is changing */ }
  }
}, 20);
