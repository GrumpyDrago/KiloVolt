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
