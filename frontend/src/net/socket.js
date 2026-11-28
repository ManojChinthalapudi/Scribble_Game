export function createConnection({ onOpen, onClose, onMessage }) {
  const scheme = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  const ws = new WebSocket(`${scheme}//${window.location.host}/ws`);

  ws.addEventListener('open', () => onOpen?.());
  ws.addEventListener('close', () => onClose?.());
  ws.addEventListener('message', (event) => {
    try {
      onMessage?.(JSON.parse(event.data));
    } catch (error) {
      console.warn('Bad server message', error);
    }
  });

  return {
    ws,
    send(type, data = {}) {
      if (ws.readyState !== WebSocket.OPEN) return false;
      ws.send(JSON.stringify({ type, data }));
      return true;
    },
    close() {
      ws.onclose = null;
      ws.close();
    }
  };
}
