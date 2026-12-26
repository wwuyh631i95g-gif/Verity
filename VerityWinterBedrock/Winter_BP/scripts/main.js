import { world, system, ItemStack } from "@minecraft/server";
import { ActionFormData } from "@minecraft/server-ui";

const GLOBE_ID = "veritywinter:snow_globe";
const PARTICLE_ID = "veritywinter:snowfall";
const MODE_KEY = "veritywinter:mode";
const TICK_STEP = 10;
const MODES = {
  light: { every: 80, label: "Лёгкий снег" },
  normal: { every: 20, label: "Обычный снег" },
  blizzard: { every: 10, label: "Сильная метель" }
};

let elapsed = 0;

function getMode(player) {
  try {
    const mode = player.getDynamicProperty(MODE_KEY);
    return typeof mode === "string" ? mode : "off";
  } catch {
    return "off";
  }
}

function setMode(player, mode) {
  try { player.setDynamicProperty(MODE_KEY, mode); } catch { }
  const labels = {
    light: "§bЛёгкий снег включён.",
    normal: "§bОбычный снегопад включён.",
    blizzard: "§fСильная метель включена. На телефоне может быть заметна нагрузка.",
    off: "§7Снегопад выключен."
  };
  try { player.sendMessage("§b[Verity Winter] §r" + (labels[mode] || labels.off)); } catch { }
}

function showMenu(player) {
  const current = getMode(player);
  const currentLabel = MODES[current]?.label || "Выключен";
  const form = new ActionFormData()
    .title("❄ Verity Winter")
    .body("Зимний режим для мира Bedrock.\n\nСейчас: " + currentLabel + "\n\nВыбери интенсивность снегопада.")
    .button("❄ Лёгкий снег")
    .button("❄❄ Обычный снегопад")
    .button("❄❄❄ Сильная метель")
    .button("☀ Выключить снег")
    .button("О проекте");

  form.show(player).then((response) => {
    if (response.canceled || response.selection === undefined) return;
    switch (response.selection) {
      case 0: setMode(player, "light"); break;
      case 1: setMode(player, "normal"); break;
      case 2: setMode(player, "blizzard"); break;
      case 3: setMode(player, "off"); break;
      case 4:
        player.sendMessage("§b[Verity Winter] §rСнег создаётся отдельными частицами вокруг игрока. Мирные постройки и блоки не изменяются. Используй снежный шар повторно, чтобы открыть меню.");
        break;
    }
  }).catch(() => {
    try { player.sendMessage("§cНе удалось открыть меню. Повтори использование снежного шара."); } catch { }
  });
}

function hasGlobe(player) {
  try {
    const inventory = player.getComponent("minecraft:inventory");
    const container = inventory && inventory.container;
    if (!container) return false;
    for (let slot = 0; slot < container.size; slot++) {
      const stack = container.getItem(slot);
      if (stack && stack.typeId === GLOBE_ID) return true;
    }
  } catch { }
  return false;
}

function giveGlobe(player) {
  try {
    if (hasGlobe(player)) return;
    const inventory = player.getComponent("minecraft:inventory");
    const container = inventory && inventory.container;
    if (!container) return;
    const leftover = container.addItem(new ItemStack(GLOBE_ID, 1));
    if (leftover) player.dimension.spawnItem(leftover, player.location);
    player.sendMessage("§b[Verity Winter] §rТебе выдан §fСнежный шар§r. Возьми его в руку и используй, чтобы настроить снегопад.");
  } catch {
    try { player.sendMessage("§b[Verity Winter] §rСоздай снежный шар на верстаке: снег + стекло + синяя краска."); } catch { }
  }
}

world.afterEvents.playerSpawn.subscribe((event) => {
  if (!event.initialSpawn) return;
  system.runTimeout(() => giveGlobe(event.player), 30);
});

world.afterEvents.itemUse.subscribe((event) => {
  if (!event.itemStack || event.itemStack.typeId !== GLOBE_ID) return;
  system.runTimeout(() => showMenu(event.source), 1);
});

system.runInterval(() => {
  elapsed += TICK_STEP;
  for (const player of world.getPlayers()) {
    const mode = getMode(player);
    const settings = MODES[mode];
    if (!settings || elapsed % settings.every !== 0) continue;
    try {
      const p = player.location;
      player.dimension.spawnParticle(PARTICLE_ID, { x: p.x, y: p.y, z: p.z });
    } catch { /* a dimension may briefly be unavailable during world transitions */ }
  }
}, TICK_STEP);