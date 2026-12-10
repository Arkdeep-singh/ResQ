package com.example.resqv2.transport.wifidirect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log

class WifiP2pBroadcastReceiver(
    private val manager: WifiP2pManager?,
    private val channel: WifiP2pManager.Channel?,
    private val transportManager: WifiDirectTransportManager,
) : BroadcastReceiver() {

    companion object {
        private const val TAG = "RESQ_P2P_RECEIVER"
    }

    override fun onReceive(context: Context, intent: Intent) {

        when (intent.action) {

            WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {

                val state = intent.getIntExtra(
                    WifiP2pManager.EXTRA_WIFI_STATE,
                    -1
                )

                val enabled =
                    state == WifiP2pManager.WIFI_P2P_STATE_ENABLED

                transportManager.setWifiP2pEnabled(enabled)

                Log.d(TAG, "Wi-Fi P2P enabled: $enabled")
            }

            WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {

                if (manager == null || channel == null) return

                try {

                    manager.requestPeers(channel) { peers ->

                        Log.d(
                            TAG,
                            "Discovered peers: ${peers.deviceList.size}"
                        )

                        transportManager.onPeersAvailable(peers)
                    }

                } catch (e: SecurityException) {

                    Log.e(TAG, "Peer permission error", e)
                }
            }

            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {

                if (manager == null || channel == null) return

                try {

                    manager.requestConnectionInfo(channel) { info ->

                        Log.d(
                            TAG,
                            "Group formed: ${info.groupFormed}"
                        )

                        Log.d(
                            TAG,
                            "Group owner: ${info.isGroupOwner}"
                        )

                        Log.d(
                            TAG,
                            "Owner address: ${info.groupOwnerAddress?.hostAddress}"
                        )

                        transportManager.onConnectionInfoAvailable(info)
                    }

                } catch (e: SecurityException) {

                    Log.e(TAG, "Connection permission error", e)
                }
            }

            WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {

                Log.d(TAG, "Local P2P device information changed")
            }
        }
    }
}