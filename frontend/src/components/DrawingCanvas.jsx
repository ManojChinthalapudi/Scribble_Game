import { useCallback, useEffect, useRef, useState } from 'react';

const COLORS = ['#ff5a6e', '#ffd23f', '#5ad1a4', '#54a8ff', '#b57bff', '#ffffff', '#23243c'];

function paintSegment(ctx, from, to, stroke, canvas) {
  ctx.save();
  ctx.globalCompositeOperation = stroke.tool === 'erase' ? 'destination-out' : 'source-over';
  ctx.strokeStyle = stroke.tool === 'erase' ? 'rgba(0,0,0,1)' : stroke.color;
  ctx.lineWidth = stroke.tool === 'erase' ? stroke.size * 2 : stroke.size;
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  ctx.beginPath();
  ctx.moveTo(from.x * canvas.clientWidth, from.y * canvas.clientHeight);
  if (from.x === to.x && from.y === to.y) {
    ctx.lineTo(from.x * canvas.clientWidth + 0.1, from.y * canvas.clientHeight + 0.1);
  } else {
    ctx.lineTo(to.x * canvas.clientWidth, to.y * canvas.clientHeight);
  }
  ctx.stroke();
  ctx.restore();
}

function paintStroke(ctx, stroke, canvas) {
  const points = stroke.points || [];
  if (points.length === 0) return;
  paintSegment(ctx, points[0], points[0], stroke, canvas);
  for (let i = 1; i < points.length; i++) {
    paintSegment(ctx, points[i - 1], points[i], stroke, canvas);
  }
}

export default function DrawingCanvas({ canDraw, drawListener, send, resetKey }) {
  const canvasRef = useRef(null);
  const strokesRef = useRef([]);
  const currentRef = useRef(null);
  const drawingRef = useRef(false);
  const lastSentRef = useRef(0);
  const [color, setColor] = useState(COLORS[0]);
  const [size, setSize] = useState(4);
  const [erase, setErase] = useState(false);

  const redraw = useCallback(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    for (const stroke of strokesRef.current) {
      paintStroke(ctx, stroke, canvas);
    }
  }, []);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return undefined;
    const resize = () => {
      const rect = canvas.getBoundingClientRect();
      const dpr = window.devicePixelRatio || 1;
      canvas.width = Math.max(1, Math.round(rect.width * dpr));
      canvas.height = Math.max(1, Math.round(rect.height * dpr));
      redraw();
    };
    resize();
    const observer = new ResizeObserver(resize);
    observer.observe(canvas);
    return () => observer.disconnect();
  }, [redraw]);

  useEffect(() => {
    const handler = (msg) => {
      const data = msg.data || {};
      if (msg.type === 'clear') {
        strokesRef.current = [];
        redraw();
        return;
      }
      if (msg.type === 'canvas') {
        strokesRef.current = (data.strokes || []).map((stroke) => ({
          points: stroke.points || [],
          color: stroke.color || '#ffffff',
          size: stroke.size || 4,
          tool: stroke.tool || 'pen'
        }));
        redraw();
        return;
      }
      if (msg.type === 'draw') {
        const stroke = {
          points: data.points || [],
          color: data.color || '#ffffff',
          size: data.size || 4,
          tool: data.tool || 'pen'
        };
        strokesRef.current.push(stroke);
        const canvas = canvasRef.current;
        if (canvas) {
          paintStroke(canvas.getContext('2d'), stroke, canvas);
        }
      }
    };
    drawListener.current = handler;
    send('requestCanvas');
    return () => {
      if (drawListener.current === handler) drawListener.current = null;
    };
  }, [drawListener, redraw, send]);

  useEffect(() => {
    strokesRef.current = [];
    redraw();
  }, [resetKey, redraw]);

  const pointFrom = (event) => {
    const rect = canvasRef.current.getBoundingClientRect();
    return {
      x: Math.max(0, Math.min(1, (event.clientX - rect.left) / rect.width)),
      y: Math.max(0, Math.min(1, (event.clientY - rect.top) / rect.height))
    };
  };

  const flush = (final) => {
    const stroke = currentRef.current;
    if (!stroke || stroke.points.length === 0) return;
    if (!final && stroke.points.length < 2) return;
    const chunk = { ...stroke, points: stroke.points.slice() };
    send('draw', {
      points: chunk.points,
      color: chunk.color,
      size: chunk.size,
      tool: chunk.tool
    });
    strokesRef.current.push(chunk);
    const last = chunk.points[chunk.points.length - 1];
    currentRef.current = final ? null : { ...stroke, points: [last] };
    lastSentRef.current = performance.now();
  };

  const onPointerDown = (event) => {
    if (!canDraw) return;
    event.currentTarget.setPointerCapture(event.pointerId);
    drawingRef.current = true;
    const stroke = {
      points: [pointFrom(event)],
      color,
      size,
      tool: erase ? 'erase' : 'pen'
    };
    currentRef.current = stroke;
    const canvas = canvasRef.current;
    paintSegment(canvas.getContext('2d'), stroke.points[0], stroke.points[0], stroke, canvas);
  };

  const onPointerMove = (event) => {
    if (!drawingRef.current || !currentRef.current) return;
    const point = pointFrom(event);
    const stroke = currentRef.current;
    const previous = stroke.points[stroke.points.length - 1];
    if (Math.abs(point.x - previous.x) + Math.abs(point.y - previous.y) < 0.002) return;
    stroke.points.push(point);
    const canvas = canvasRef.current;
    paintSegment(canvas.getContext('2d'), previous, point, stroke, canvas);
    if (stroke.points.length >= 3 && performance.now() - lastSentRef.current > 45) {
      flush(false);
    }
  };

  const onPointerUp = () => {
    if (!drawingRef.current) return;
    flush(true);
    drawingRef.current = false;
    currentRef.current = null;
  };

  const clear = () => {
    strokesRef.current = [];
    redraw();
    send('clear');
  };

  return (
    <div className="canvas-wrap">
      <div className="canvas-frame">
        <canvas
          ref={canvasRef}
          className={canDraw ? 'drawing-canvas can-draw' : 'drawing-canvas'}
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={onPointerUp}
          onPointerCancel={onPointerUp}
        />
        {!canDraw && <div className="canvas-watermark">Watch the drawing…</div>}
      </div>

      {canDraw && (
        <div className="toolbar">
          <div className="color-palette">
            {COLORS.map((swatch) => (
              <button
                key={swatch}
                className={`swatch ${color === swatch && !erase ? 'selected' : ''}`}
                style={{ background: swatch }}
                onClick={() => { setColor(swatch); setErase(false); }}
                aria-label={`Color ${swatch}`}
              />
            ))}
          </div>
          <div className="tool-divider" />
          <button className={`tool-button ${erase ? 'active' : ''}`} onClick={() => setErase(!erase)}>
            Eraser
          </button>
          <label className="size-control">
            Size
            <input
              type="range"
              min="2"
              max="24"
              value={size}
              onChange={(event) => setSize(Number(event.target.value))}
            />
          </label>
          <button className="tool-button danger" onClick={clear}>Clear all</button>
        </div>
      )}
    </div>
  );
}
