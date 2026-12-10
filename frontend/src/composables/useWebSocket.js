import { ref, onUnmounted } from 'vue'
import SockJS from 'sockjs-client'
import { Client } from '@stomp/stompjs'

export function useWebSocket() {
  const connected = ref(false)
  const notification = ref(null)
  let stompClient = null
  let reconnectTimer = null

  function connect() {
    const token = localStorage.getItem('token')
    if (!token) return
    if (stompClient?.active) return

    stompClient = new Client({
      webSocketFactory: () => new SockJS('/ws'),
      beforeConnect: () => {
        const latestToken = localStorage.getItem('token')
        if (!latestToken) {
          stompClient?.deactivate()
          return
        }
        stompClient.connectHeaders = { Authorization: `Bearer ${latestToken}` }
      },
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      reconnectDelay: 3000,
      onConnect: () => {
        connected.value = true
        stompClient.subscribe('/user/queue/appointment', msg => {
          try {
            notification.value = JSON.parse(msg.body)
          } catch (e) {
            notification.value = msg.body
          }
        })
      },
      onDisconnect: () => {
        connected.value = false
      },
      onWebSocketClose: () => {
        connected.value = false
      },
      onStompError: (frame) => {
        connected.value = false
        const msg = frame?.headers?.message || frame?.body || ''
        if (/令牌|认证|禁用|过期|SecurityException/.test(msg)) {
          stompClient?.deactivate()
        }
      }
    })
    stompClient.activate()
  }

  function disconnect() {
    clearTimeout(reconnectTimer)
    if (stompClient) {
      stompClient.deactivate()
      stompClient = null
    }
    connected.value = false
  }

  onUnmounted(() => disconnect())

  return { connected, notification, connect, disconnect }
}
