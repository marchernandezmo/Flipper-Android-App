package com.flipperdevices.bridge.connection.feature.rpc.storage

import com.flipperdevices.protobuf.Main

/** Fail closed: only read-only RPC and session/info commands are allowed in the LAB. */
internal object RecoveryRpcPolicy {
    fun permits(message: Main): Boolean {
        val canonical = when {
            message.storage_list_request != null -> Main(storage_list_request = message.storage_list_request)
            message.storage_read_request != null -> Main(storage_read_request = message.storage_read_request)
            message.storage_md5sum_request != null -> Main(storage_md5sum_request = message.storage_md5sum_request)
            message.storage_stat_request != null -> Main(storage_stat_request = message.storage_stat_request)
            message.storage_info_request != null -> Main(storage_info_request = message.storage_info_request)
            message.storage_timestamp_request != null -> Main(storage_timestamp_request = message.storage_timestamp_request)
            message.system_ping_request != null -> Main(system_ping_request = message.system_ping_request)
            message.system_device_info_request != null -> Main(system_device_info_request = message.system_device_info_request)
            message.system_power_info_request != null -> Main(system_power_info_request = message.system_power_info_request)
            message.system_protobuf_version_request != null ->
                Main(system_protobuf_version_request = message.system_protobuf_version_request)
            message.system_get_datetime_request != null -> Main(system_get_datetime_request = message.system_get_datetime_request)
            message.property_get_request != null -> Main(property_get_request = message.property_get_request)
            message.app_lock_status_request != null -> Main(app_lock_status_request = message.app_lock_status_request)
            message.desktop_is_locked_request != null -> Main(desktop_is_locked_request = message.desktop_is_locked_request)
            message.desktop_status_subscribe_request != null ->
                Main(desktop_status_subscribe_request = message.desktop_status_subscribe_request)
            message.desktop_status_unsubscribe_request != null ->
                Main(desktop_status_unsubscribe_request = message.desktop_status_unsubscribe_request)
            message.stop_session != null -> Main(stop_session = message.stop_session)
            else -> return false
        }
        // Reject non-default flags, unknown outer fields, or additional content.
        return message.copy(command_id = 0) == canonical
    }
}
