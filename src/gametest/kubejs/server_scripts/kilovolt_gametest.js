// Installed into run/kubejs by the installGameTestScripts task; IntegrationGameTests.kubeJsScript checks it.
// Exercises the KiloVoltEvents group and the KiloVoltScada binding the way a pack author would.

KiloVoltEvents.electricShock(e => {
  e.entity.addTag('kilovolt_js_seen')
  if (e.entity.tags.contains('kilovolt_js_half')) {
    e.damage = e.damage / 2
  }
  if (e.entity.tags.contains('kilovolt_js_cancel')) {
    e.cancel()
  }
})

KiloVoltEvents.protectionOperated(e => {
  // Record the trip on the block above the device, readable from the test.
  let r = KiloVoltScada.read(e.level, e.pos)
  if (r != null && r.tripped) {
    e.level.getBlock(e.pos.above()).set('minecraft:redstone_block')
  }
})

// Test fixture for FuelGameTests: no dev-runtime mod adds a diesel fluid, so lava stands in for one. This is the
// same path another mod's diesel takes: its fluid in c:diesel, which the kilovolt:liquid_fuels data map burns.
ServerEvents.tags('fluid', e => {
  e.add('c:diesel', ['minecraft:lava', 'minecraft:flowing_lava'])
})

// Recipe schemas: IntegrationGameTests.kubeJsRecipes reads these back from the recipe manager.
ServerEvents.recipes(e => {
  e.recipes.kilovolt.crushing('minecraft:diamond', ['2x minecraft:coal_block'], 10000)
    .byproduct({item: 'minecraft:emerald', chance: 0.25})
    .id('kilovolt:kubejs_test/diamond')
  e.recipes.kilovolt.water_electrolysis('', [], 50000)
    .fluid(Fluid.of('minecraft:lava', 100))
    .fluidResult(Fluid.of('kilovolt:hydrogen', 100))
    .id('kilovolt:kubejs_test/hydrogen')
})
