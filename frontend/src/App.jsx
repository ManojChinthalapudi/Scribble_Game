import { useCallback, useEffect, useRef, useState } from 'react';
import Home from './components/Home.jsx';
import Lobby from './components/Lobby.jsx';
import Game from './components/Game.jsx';
import ScoringPanel from './components/ScoringPanel.jsx';
import { createConnection } from './net/socket.js';

const NAME_KEY = 'scribble-party.name';
const ID_KEY = 'scribble-party.playerId';

export default function App() {
  const [name, setName] = useState(() => localStorage.getItem(NAME_KEY) || '');
  const [roomInput, setRoomInput] = useState(
    () => new URLSearchParams(window.location.search).get('room') || ''
  );
  const [state, setState] = useState(null);
  const [messages, setMessages] = useState([]);
  const [toast, setToast] = useState('');
  const [scoring, setScoring] = useState(null);
  const [showScoring, setShowScoring] = useState(false);
  const [connected, setConnected] = useState(false);

  const identity = useRef({
    name: '',
    room: '',
    playerId: localStorage.getItem(ID_KEY) || null
  });
  const connRef = useRef(null);
  const pendingRef = useRef(null);
  const drawListener = useRef(null);
  const reconnectTimer = useRef(null);
  const alive = useRef(true);

  const send = useCallback((type, data = {}) => {
    const conn = connRef.current;
    if (conn?.send(type, data)) {
      return;
    }
    pendingRef.current = { type, data };
  }, []);

  const connect = useCallback(() => {
    const existing = connRef.current;
    if (existing && [WebSocket.OPEN, WebSocket.CONNECTING].includes(existing.ws.readyState)) {
      return existing;
    }

    const conn = createConnection({
      onOpen() {
        if (!alive.current) return;
        setConnected(true);
        const pending = pendingRef.current;
        pendingRef.current = null;
        if (pending) {
          conn.send(pending.type, pending.data);
        } else if (identity.current.room && identity.current.playerId) {
          conn.send('join', {
            roomCode: identity.current.room,
            name: identity.current.name,
            playerId: identity.current.playerId
          });
        }
      },
      onClose() {
        if (!alive.current) return;
        setConnected(false);
        if (identity.current.room) {
          window.clearTimeout(reconnectTimer.current);
          reconnectTimer.current = window.setTimeout(connect, 1500);
        }
      },
      onMessage(msg) {
        if (!alive.current) return;
        const data = msg.data || {};
        switch (msg.type) {
          case 'state':
            setState(data);
            break;
          case 'joined':
            identity.current.room = data.roomCode;
            identity.current.playerId = data.playerId;
            localStorage.setItem(ID_KEY, data.playerId);
            window.history.replaceState(null, '', `${window.location.pathname}?room=${data.roomCode}`);
            setMessages([]);
            break;
          case 'chat':
            setMessages((prev) => [...prev.slice(-120), data]);
            break;
          case 'correct':
            setMessages((prev) => [...prev.slice(-120), { ...data, kind: 'correctSummary' }]);
            break;
          case 'penalty':
            setMessages((prev) => [...prev.slice(-120), { ...data, kind: 'penalty' }]);
            break;
          case 'error':
            setToast(data.message || 'Something went wrong');
            break;
          case 'draw':
          case 'clear':
          case 'canvas':
            drawListener.current?.(msg);
            break;
          default:
            break;
        }
      }
    });

    connRef.current = conn;
    return conn;
  }, []);

  useEffect(() => {
    alive.current = true;
    fetch('/api/scoring')
      .then((response) => response.json())
      .then(setScoring)
      .catch(() => {});

    if (identity.current.room && identity.current.playerId) {
      connect();
    }
    return () => {
      alive.current = false;
      window.clearTimeout(reconnectTimer.current);
      connRef.current?.close();
    };
  }, [connect]);

  useEffect(() => {
    if (!toast) return undefined;
    const timer = window.setTimeout(() => setToast(''), 3200);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const enter = useCallback((type, payload) => {
    identity.current.name = payload.name;
    identity.current.room = type === 'join' ? String(payload.roomCode).toUpperCase() : '';
    localStorage.setItem(NAME_KEY, payload.name);
    setMessages([]);
    connect();
    send(type, payload);
  }, [connect, send]);

  const handleCreate = (playerName) => enter('create', { name: playerName });

  const handleJoin = (roomCode, playerName) =>
    enter('join', {
      roomCode: String(roomCode).toUpperCase(),
      name: playerName,
      playerId: localStorage.getItem(ID_KEY) || null
    });

  const handleLeave = () => {
    send('leave');
    identity.current.room = '';
    window.history.replaceState(null, '', window.location.pathname);
    setState(null);
    setMessages([]);
  };

  const phase = state?.phase;
  const screen = phase === 'LOBBY' ? 'lobby' : phase ? 'game' : 'home';
  const code = state?.roomCode || identity.current.room;
  const inviteUrl = code
    ? `${window.location.origin}${window.location.pathname}?room=${code}`
    : '';
  const shareMessage = `Join my Scribble Party room ${code}! ${inviteUrl}`;
  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(shareMessage)}`;
  const shareWhatsApp = () => window.open(whatsappUrl, '_blank', 'noopener,noreferrer');

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">✎</span>
          <div>
            <strong>Scribble Party</strong>
            <small>Draw fast. Guess faster. Score differently.</small>
          </div>
        </div>

        <div className="topbar-actions">
          {code && (
            <>
              <button className="code-chip" onClick={() => navigator.clipboard?.writeText(inviteUrl)} title="Copy invite link">
                Room <b>{code}</b> <span>⧉</span>
              </button>
              <button className="whatsapp-button" onClick={shareWhatsApp} title="Share invite on WhatsApp">
                WhatsApp ↗
              </button>
            </>
          )}
          <span className={`status ${connected ? 'online' : ''}`}>
            <i /> {connected ? 'Connected' : 'Offline'}
          </span>
          <button className="ghost-button" onClick={() => setShowScoring(true)}>
            Scoring rules
          </button>
          {screen !== 'home' && (
            <button className="ghost-button danger" onClick={handleLeave}>Leave</button>
          )}
        </div>
      </header>

      <main>
        {screen === 'home' && (
          <Home
            name={name}
            setName={setName}
            roomInput={roomInput}
            setRoomInput={setRoomInput}
            onCreate={handleCreate}
            onJoin={handleJoin}
            scoring={scoring}
            onShowScoring={() => setShowScoring(true)}
          />
        )}

        {screen === 'lobby' && (
          <Lobby
            state={state}
            send={send}
            playerId={identity.current.playerId}
            inviteUrl={inviteUrl}
            onCopy={() => navigator.clipboard?.writeText(inviteUrl)}
            onShare={shareWhatsApp}
          />
        )}

        {screen === 'game' && (
          <Game
            state={state}
            send={send}
            messages={messages}
            drawListener={drawListener}
            playerId={identity.current.playerId}
            inviteUrl={inviteUrl}
            onShare={shareWhatsApp}
          />
        )}
      </main>

      {toast && <div className="toast" role="status">{toast}</div>}

      {showScoring && (
        <ScoringPanel rules={scoring} onClose={() => setShowScoring(false)} />
      )}
    </div>
  );
}
