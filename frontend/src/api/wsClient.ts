import { getWsUrl } from './client';

export type WsMessageHandler = (msg: any) => void;

export class ReconnectingWebSocket {
    private path: string;
    private onMessage: WsMessageHandler;
    private onStatusChange?: (connected: boolean) => void;
    private ws: WebSocket | null = null;
    private closedByUser = false;
    private attempt = 0;
    private timer: number | null = null;
    private readonly delays = [1000, 2000, 4000, 8000, 16000];

    constructor(
        path: string,
        onMessage: WsMessageHandler,
        onStatusChange?: (connected: boolean) => void
    ) {
        this.path = path;
        this.onMessage = onMessage;
        this.onStatusChange = onStatusChange;
        this.connect();
    }

    private connect() {
        if (this.closedByUser) return;
        this.ws = new WebSocket(getWsUrl(this.path));

        this.ws.onopen = () => {
            this.attempt = 0;
            this.onStatusChange?.(true);
        };

        this.ws.onmessage = (ev) => {
            try {
                const parsed = JSON.parse(ev.data);
                this.onMessage(parsed);
            } catch {
                // Ignorer les trames non JSON
            }
        };

        this.ws.onclose = () => {
            this.onStatusChange?.(false);
            if (this.closedByUser) return;
            const delay = this.delays[Math.min(this.attempt, this.delays.length - 1)];
            this.attempt += 1;
            this.timer = window.setTimeout(() => this.connect(), delay);
        };
    }

    send(payload: unknown): boolean {
        if (this.ws && this.ws.readyState === WebSocket.OPEN) {
            this.ws.send(JSON.stringify(payload));
            return true;
        }
        return false;
    }

    isOpen(): boolean {
        return this.ws != null && this.ws.readyState === WebSocket.OPEN;
    }

    close() {
        this.closedByUser = true;
        if (this.timer !== null) {
            clearTimeout(this.timer);
        }
        this.ws?.close();
    }
}