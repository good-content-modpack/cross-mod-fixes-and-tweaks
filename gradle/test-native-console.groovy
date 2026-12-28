import java.util.concurrent.atomic.AtomicReference

def contract = new GroovyShell().evaluate(new File('gradle/native-console.groovy'))
[
    '[main/INFO] [other/]: quoted Mixin apply failed',
    '[main/INFO] [other/]: quoted WorldGenRegion Tried to access a block entity before it was created.',
    '[main/INFO] [other/]: quoted LevelChunk Tried to load but failed at location',
    '[main/INFO] [main/ERROR] quoted payload is not a native header',
    '[main/WARN] [mixin/]: User quoted Mixin apply failed',
].each { assert !contract.failureLine(it) : it }
[
    '[main/ERROR] failed', '[Server thread/FATAL] failed',
    '[01Nov2026 12:00:00.000] [main/WARN] [mixin/]: Mixin apply failed loading hook',
    '[main/INFO] Mixin apply failed',
    'net.minecraftforge.fml.config.ConfigFileTypeHandler$ConfigLoadingException: Failed loading config file example',
    '[main/WARN] [net.minecraft.world.level.chunk.LevelChunk/]: Tried to load a block entity but failed at location',
    '[main/WARN] [net.minecraft.server.level.WorldGenRegion/]: Tried to access a block entity before it was created.',
].each { assert contract.failureLine(it) : it }

def injected = new IOException('failed forwarder')
def broken = new OutputStream() {
    @Override void write(int b) { throw injected }
    @Override void write(byte[] bytes, int offset, int length) { throw injected }
    @Override void flush() { throw new IOException('flush') }
}
[true, false].each { forwarderFails ->
    def healthy = new ByteArrayOutputStream()
    def fault = new AtomicReference<Throwable>()
    def tee = contract.tee(forwarderFails ? broken : healthy, forwarderFails ? healthy : broken, fault)
    tee.write('sample'.bytes, 1, 4); tee.write(10); tee.flush()
    assert healthy.toString('UTF-8') == 'ampl\n'
    assert fault.get().is(injected)
}
println 'Native console: anchored logger/message and independent failure capture units passed'
