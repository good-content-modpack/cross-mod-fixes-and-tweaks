import java.util.concurrent.atomic.AtomicReference

// The child console can be pumped by two threads. Drain both sinks even if one fails,
// retaining a failure for the gating task rather than relying on async pump propagation.
def tee = { OutputStream original, OutputStream capture, AtomicReference<Throwable> fault ->
    Objects.requireNonNull(original, 'Native forwarding requires an effective original stream')
    Objects.requireNonNull(capture, 'Native forwarding requires an owned capture stream')
    Objects.requireNonNull(fault, 'Native forwarding requires a fault recorder')
    new OutputStream() {
        private void both(Closure write) {
            synchronized (capture) {
                for (OutputStream stream : [original, capture]) {
                    try { write.call(stream) }
                    catch (IOException | RuntimeException failure) { fault.compareAndSet(null, failure) }
                }
            }
        }
        @Override void write(int value) { both { OutputStream stream -> stream.write(value) } }
        @Override void write(byte[] bytes, int offset, int length) {
            both { OutputStream stream -> stream.write(bytes, offset, length) }
        }
        @Override void flush() {
            both { OutputStream stream ->
                stream.flush()
                if (stream instanceof PrintStream && stream.checkError()) throw new IOException('Native print stream failed')
            }
        }
        // Only the finalizer owns the capture stream.
        @Override void close() { flush() }
    }
}

def failureLine = { String line ->
    if (line.startsWith('net.minecraftforge.fml.config.ConfigFileTypeHandler$ConfigLoadingException: Failed loading config file ') ||
            line.startsWith('Mixin apply failed')) return true
    def header = line =~ /^(?:\[[0-9][^\]\r\n]*\]\s+)?\[(?:[^\]\r\n]+\/)?(TRACE|DEBUG|INFO|WARN|ERROR|FATAL)\](?:\s+|$)(?:\[([^\]\r\n]+)\]:\s*)?(.*)$/
    if (!header.matches()) return false
    if (header[0][1] in ['ERROR', 'FATAL']) return true
    String logger = (header[0][2] ?: '').replaceFirst('/$', '')
    String message = header[0][3]
    if ((logger == '' || logger.equalsIgnoreCase('mixin')) && message.startsWith('Mixin apply failed')) return true
    if ((logger == 'LevelChunk' || logger.endsWith('.LevelChunk') || logger.endsWith('/LevelChunk')) &&
            message.startsWith('Tried to load') && (message.contains('but failed at location') ||
            message.contains('but found not block entity block'))) return true
    return (logger == 'WorldGenRegion' || logger.endsWith('.WorldGenRegion') || logger.endsWith('/WorldGenRegion')) &&
            message.startsWith('Tried to access a block entity before it was created.')
}

[tee: tee, failureLine: failureLine]
