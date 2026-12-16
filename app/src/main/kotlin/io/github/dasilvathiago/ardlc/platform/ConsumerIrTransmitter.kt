package io.github.dasilvathiago.ardlc.platform

import android.content.Context
import android.hardware.ConsumerIrManager
import io.github.dasilvathiago.ardlc.control.IrTransmitter

class ConsumerIrTransmitter(context: Context) : IrTransmitter {
    private val manager =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    override val isAvailable: Boolean by lazy { manager?.hasIrEmitter() == true }

    override fun transmit(frequencyHz: Int, pattern: IntArray) {
        val m = manager ?: error("Sem emissor infravermelho")
        m.transmit(frequencyHz, pattern)
    }
}
