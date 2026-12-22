package com.flipperdevices.bridge.connection.feature.rpc.storage

import com.flipperdevices.bridge.connection.feature.rpc.model.wrapToRequest
import com.flipperdevices.protobuf.Main
import com.flipperdevices.protobuf.storage.DeleteRequest
import com.flipperdevices.protobuf.storage.ListRequest
import com.flipperdevices.protobuf.storage.ReadRequest
import com.flipperdevices.protobuf.storage.WriteRequest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryRpcPolicyTest {
    @Test
    fun `reading NFC files is allowed`() {
        assertTrue(RecoveryRpcPolicy.permits(Main(storage_list_request = ListRequest(path = "/ext/nfc"))))
        assertTrue(RecoveryRpcPolicy.permits(Main(storage_read_request = ReadRequest(path = "/ext/nfc/test.nfc"))))
    }

    @Test
    fun `write and delete requests are rejected`() {
        assertFalse(RecoveryRpcPolicy.permits(Main(storage_write_request = WriteRequest(path = "/ext/nfc/test.nfc"))))
        assertFalse(RecoveryRpcPolicy.permits(Main(storage_delete_request = DeleteRequest(path = "/ext/nfc/test.nfc"))))
        assertFalse(RecoveryRpcPolicy.permits(Main()))
    }

    @Test
    fun `mixed batch is rejected before anything enters the queue`() {
        val queue = FRequestStorage()
        val valid = Main(storage_list_request = ListRequest(path = "/ext/nfc")).wrapToRequest()
        val invalid = Main(storage_delete_request = DeleteRequest(path = "/ext/nfc/test.nfc")).wrapToRequest()
        assertTrue(runCatching { queue.sendRequest(valid, invalid) }.exceptionOrNull() is IllegalArgumentException)
        assertNull(queue.getNextRequest(timeout = 1))
    }
}
