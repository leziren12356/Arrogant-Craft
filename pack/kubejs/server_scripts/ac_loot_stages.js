// requires: lootjs
// Minecraft 1.21.1 · KubeJS 2101.7.2 · LootJS 3.7.0
// 阶段属于玩家，与 /acmode 的世界难度无关。只修改本文件声明的阶段。
const AC_LOOT = {
  names: ['未初始化', '基础加工', '自动化', '高级材料'],
  // 任一物品进入背包即晋级。删除对应的键即可关闭该物品的自动晋级。
  milestones: {
    'ae2:inscriber': 2,
    'enderio:alloy_smelter': 2,
    'occultism:spirit_attuned_gem': 2,
    'mekanism:metallurgic_infuser': 3,
    'draconicevolution:draconium_core': 3,
    'projecte:dark_matter': 3
  },
  // 已掷出的物品 -> [最低阶段, 未达标时的替代品]。每组替换成 1 件。
  gates: {
    'enderio:loot_capacitor': [2, 'minecraft:redstone'],
    'enderio:conductive_alloy_ingot': [2, 'minecraft:copper_ingot'],
    'enderio:dark_steel_ingot': [2, 'minecraft:iron_ingot'],
    'enderio:energetic_alloy_ingot': [2, 'minecraft:gold_ingot'],
    'enderio:pulsating_alloy_ingot': [2, 'minecraft:iron_ingot'],
    'enderio:redstone_alloy_ingot': [2, 'minecraft:redstone'],
    'enderio:vibrant_alloy_ingot': [2, 'minecraft:gold_ingot'],
    'enderio:energized_gear': [2, 'minecraft:gold_ingot'],
    'enderio:vibrant_gear': [2, 'minecraft:gold_ingot'],
    'ae2:logic_processor': [2, 'minecraft:redstone'],
    'ae2:calculation_processor': [2, 'minecraft:quartz'],
    'ae2:engineering_processor': [2, 'minecraft:gold_ingot'],
    'occultism:spirit_attuned_gem': [2, 'minecraft:amethyst_shard'],
    'mekanism:basic_control_circuit': [3, 'minecraft:redstone'],
    'mekanism:advanced_control_circuit': [3, 'minecraft:redstone'],
    'mekanism:elite_control_circuit': [3, 'minecraft:gold_ingot'],
    'mekanism:ultimate_control_circuit': [3, 'minecraft:gold_ingot'],
    'draconicevolution:draconium_core': [3, 'minecraft:diamond'],
    'draconicevolution:wyvern_core': [3, 'minecraft:diamond'],
    'projecte:dark_matter': [3, 'minecraft:obsidian'],
    'projecte:red_matter': [3, 'minecraft:obsidian']
  },
  // 只对列出的主表额外掷一次，避免子表、村民礼物、方块或钓鱼重复加奖。
  chests: {
    chance: 0.35,
    tables: [
      'minecraft:chests/simple_dungeon', 'minecraft:chests/abandoned_mineshaft',
      'minecraft:chests/desert_pyramid', 'minecraft:chests/jungle_temple',
      'minecraft:chests/stronghold_corridor', 'minecraft:chests/stronghold_crossing',
      'minecraft:chests/nether_bridge', 'minecraft:chests/end_city_treasure'
    ],
    1: ['create:andesite_alloy', 'immersiveengineering:component_iron', 'ars_nouveau:source_gem'],
    2: ['ae2:fluix_crystal', 'enderio:conductive_alloy_ingot', 'occultism:spirit_attuned_gem'],
    3: ['mekanism:alloy_infused', 'draconicevolution:draconium_ingot', 'ae2:engineering_processor']
  },
  mobs: {
    chance: 0.02,
    tables: ['minecraft:entities/zombie', 'minecraft:entities/husk',
      'minecraft:entities/skeleton', 'minecraft:entities/stray', 'minecraft:entities/spider'],
    1: ['minecraft:copper_ingot', 'minecraft:iron_nugget', 'minecraft:amethyst_shard'],
    2: ['minecraft:redstone', 'ae2:certus_quartz_crystal', 'enderio:iron_gear'],
    3: ['mekanism:ingot_osmium', 'enderio:redstone_alloy_ingot', 'ae2:fluix_crystal']
  }
}

function acLootLevel(player) {
  if (!player || !player.isPlayer()) return 1
  if (player.stages.has('ac_stage_3')) return 3
  return player.stages.has('ac_stage_2') ? 2 : 1
}

function acLootSet(player, level, exact) {
  const before = acLootLevel(player)
  const next = exact ? level : Math.max(before, level)
  player.stages.set('ac_stage_1', true)
  player.stages.set('ac_stage_2', next >= 2)
  player.stages.set('ac_stage_3', next >= 3)
  if (!player.stages.has('ac_stage_1') || acLootLevel(player) !== next) return 0
  if (next !== before) {
    player.tell('战利品阶段已更新为第 ' + next + ' 阶段 · ' + AC_LOOT.names[next] + '。新生成的战利品立即生效。')
  }
  return next
}

// 登录时检查已有背包。游戏中只检查发生变化的格子。
PlayerEvents.loggedIn(event => {
  const player = event.player
  let level = acLootLevel(player)
  const inv = player.inventory
  for (let i = 0; i < inv.getSlots(); i++) {
    level = Math.max(level, AC_LOOT.milestones[inv.getStackInSlot(i).id] || 1)
  }
  acLootSet(player, level, false)
})

PlayerEvents.inventoryChanged(event => {
  const level = AC_LOOT.milestones[event.item.id]
  if (level && level > acLootLevel(event.player)) acLootSet(event.player, level, false)
})

ServerEvents.commandRegistry(event => {
  const C = event.commands
  const A = event.arguments
  const status = ctx => {
    const player = ctx.source.getPlayerOrException()
    const level = acLootLevel(player)
    player.tell('当前战利品阶段 ' + level + ' · ' + AC_LOOT.names[level])
    return level
  }
  const root = C.literal('acstage').executes(status).then(C.literal('status').executes(status))
  const actions = ['grant', 'set']
  const stages = [1, 2, 3]
  actions.forEach(action => {
    const node = C.literal(action).requires(src => src.hasPermission(2))
    stages.forEach(level => {
      const apply = player => acLootSet(player, level, action === 'set')
      node.then(C.literal(String(level))
        .executes(ctx => apply(ctx.source.getPlayerOrException()))
        .then(C.argument('targets', A.PLAYERS.create(event)).executes(ctx => {
          const targets = A.PLAYERS.getResult(ctx, 'targets')
          let updated = 0
          targets.forEach(player => {
            if (apply(player)) updated++
          })
          return updated
        })))
    })
    root.then(node)
  })
  event.register(root)
})

function acLootRoll(ctx, loot, actor, pool) {
  const player = actor && actor.isPlayer() && !actor.isFakePlayer() ? actor : null
  const level = acLootLevel(player)
  loot.modifyItems(stack => {
    const gate = AC_LOOT.gates[stack.id]
    return gate && level < gate[0] ? Item.of(gate[1]) : stack
  })
  // 无玩家的开箱或环境击杀按第一阶段过滤，不生成额外奖励。
  if (!player || pool.tables.indexOf(String(ctx.getId())) < 0) return
  if (ctx.getRandom().nextFloat() >= pool.chance) return
  const options = pool[level].filter(id => Item.exists(id))
  if (options.length) loot.addItem(Item.of(options[ctx.getRandom().nextInt(options.length)]))
}

LootJS.modifiers(event => {
  event.addTableModifier(LootType.CHEST).customAction((ctx, loot) => {
    acLootRoll(ctx, loot, ctx.getEntity(), AC_LOOT.chests)
  })
  event.addTableModifier(LootType.ENTITY).customAction((ctx, loot) => {
    acLootRoll(ctx, loot, ctx.getAttackingEntity(), AC_LOOT.mobs)
  })
})
