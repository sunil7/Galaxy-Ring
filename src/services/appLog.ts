export interface LogEntry {
  id: string;
  timestamp: number;
  formattedTime: string;
  level: 'D' | 'I' | 'W' | 'E';
  tag: string;
  message: string;
}

type LogListener = (logs: LogEntry[]) => void;

class AppLogService {
  private logs: LogEntry[] = [];
  private listeners: Set<LogListener> = new Set();
  private maxLogs = 500;

  constructor() {
    this.i('GalaxyRing', 'Galaxy Ring Companion & Telemetry System initialized');
    this.i('BleManager', 'Bluetooth LE 5.3 adapter ready. Device address: E4:7B:A2:91:34:F8');
    this.i('HealthConnect', 'Health Connect client connected. Reading HeartRate, SpO2, Sleep, Steps');
    this.i('RoomDb', 'Local RingDatabase initialized (v1). Offline encryption active');
  }

  public subscribe(listener: LogListener): () => void {
    this.listeners.add(listener);
    listener([...this.logs]);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private notify() {
    const copy = [...this.logs];
    this.listeners.forEach((fn) => fn(copy));
  }

  private log(level: 'D' | 'I' | 'W' | 'E', tag: string, message: string) {
    const now = new Date();
    const formattedTime = now.toTimeString().split(' ')[0] + '.' + String(now.getMilliseconds()).padStart(3, '0');
    const entry: LogEntry = {
      id: Math.random().toString(36).substring(2, 9),
      timestamp: Date.now(),
      formattedTime,
      level,
      tag,
      message,
    };
    this.logs.unshift(entry);
    if (this.logs.length > this.maxLogs) {
      this.logs.pop();
    }
    this.notify();
  }

  public d(tag: string, message: string) {
    this.log('D', tag, message);
  }

  public i(tag: string, message: string) {
    this.log('I', tag, message);
  }

  public w(tag: string, message: string) {
    this.log('W', tag, message);
  }

  public e(tag: string, message: string) {
    this.log('E', tag, message);
  }

  public clear() {
    this.logs = [];
    this.notify();
  }

  public getLogs(): LogEntry[] {
    return [...this.logs];
  }
}

export const AppLog = new AppLogService();
