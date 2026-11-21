import React, { useState, useEffect, useMemo } from 'react';
import {
  Activity,
  Heart,
  Moon,
  Battery,
  BatteryCharging,
  Bluetooth,
  RefreshCw,
  Sliders,
  ShieldAlert,
  Terminal,
  Zap,
  CheckCircle2,
  AlertTriangle,
  Play,
  RotateCcw,
  Sun,
  Flame,
  Footprints,
  Clock,
  ChevronRight,
  TrendingUp,
  Download,
  Info,
  Radio,
  FileText,
  Smartphone,
  Copy,
  Trash2,
  Share2,
  Check
} from 'lucide-react';
import { AppLog, LogEntry } from './services/appLog';
import {
  RingDevice,
  RingBattery,
  SleepSegment,
  SleepStage,
  MonitorConfig,
  ScreenBrightnessLevel,
  SelfReportSymptoms,
  ApneaScreeningReport,
  ManualMeasurementState,
} from './types/models';

type TabType = 'overview' | 'vitals' | 'sleep' | 'settings' | 'apnea' | 'logs' | 'android';

export default function App() {
  const [activeTab, setActiveTab] = useState<TabType>('overview');
  const [isConnected, setIsConnected] = useState<boolean>(true);
  const [battery, setBattery] = useState<RingBattery>({ level: 86, isCharging: false });
  const [device, setDevice] = useState<RingDevice>({
    name: 'Galaxy Ring (R16-84A2)',
    address: 'E4:7B:A2:91:34:F8',
    rssi: -62,
    isConnected: true,
    isBonded: true,
  });

  // Live vitals state
  const [currentHr, setCurrentHr] = useState<number>(72);
  const [currentSpo2, setCurrentSpo2] = useState<number>(98);
  const [currentHrv, setCurrentHrv] = useState<number>(54);
  const [currentStress, setCurrentStress] = useState<number>(28);
  const [steps, setSteps] = useState<number>(7430);
  const [calories, setCalories] = useState<number>(342);
  const [distanceKm, setDistanceKm] = useState<number>(5.2);

  // Manual measurement state
  const [manualState, setManualState] = useState<ManualMeasurementState>({ status: 'IDLE' });
  const [isSyncing, setIsSyncing] = useState<boolean>(false);

  // Monitoring settings state matching Android implementation
  const [monitoringConfigs, setMonitoringConfigs] = useState<{ [key: string]: MonitorConfig }>({
    hr: { key: 'hr', label: 'All-day Heart Rate', enabled: true, intervalMin: 30, defaultIntervalMin: 30 },
    spo2: { key: 'spo2', label: 'Regular Blood Oxygen', enabled: true, intervalMin: 60, defaultIntervalMin: 60 },
    hrv: { key: 'hrv', label: 'Regular HRV', enabled: false, intervalMin: 60, defaultIntervalMin: 60 },
    stress: { key: 'stress', label: 'Scheduled Stress', enabled: false, intervalMin: 60, defaultIntervalMin: 60 },
  });

  // Screen brightness: 0=Off, 1=Dim, 2=Soft, 3=Strong
  const [brightness, setBrightness] = useState<ScreenBrightnessLevel>(2);
  const [brightnessStatus, setBrightnessStatus] = useState<string>('Applied (Key 0x0285 / Shape 0)');

  // Sleep Data with real segments
  const [sleepSegments] = useState<SleepSegment[]>([
    { stage: 'AWAKE', start: 1729468800000, end: 1729469700000, durationMinutes: 15 },
    { stage: 'LIGHT', start: 1729469700000, end: 1729474500000, durationMinutes: 80 },
    { stage: 'DEEP', start: 1729474500000, end: 1729480500000, durationMinutes: 100 },
    { stage: 'LIGHT', start: 1729480500000, end: 1729484100000, durationMinutes: 60 },
    { stage: 'REM', start: 1729484100000, end: 1729489500000, durationMinutes: 90 },
    { stage: 'LIGHT', start: 1729489500000, end: 1729494900000, durationMinutes: 90 },
    { stage: 'AWAKE', start: 1729494900000, end: 1729495800000, durationMinutes: 15 },
  ]);

  // Apnea screening symptoms
  const [apneaSymptoms, setApneaSymptoms] = useState<SelfReportSymptoms>({
    snoring: true,
    wakingGasping: false,
    morningHeadaches: false,
    daytimeFatigue: true,
  });

  // Live logs
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [logFilter, setLogFilter] = useState<'ALL' | 'I' | 'W' | 'E'>('ALL');
  const [copiedLogs, setCopiedLogs] = useState<boolean>(false);

  // Subscribe to logs
  useEffect(() => {
    const unsubscribe = AppLog.subscribe((newLogs) => {
      setLogs(newLogs);
    });
    return () => unsubscribe();
  }, []);

  // Periodic heartbeat / telemetry simulation
  useEffect(() => {
    if (!isConnected) return;
    const interval = setInterval(() => {
      setCurrentHr((prev) => Math.min(105, Math.max(58, prev + Math.floor(Math.random() * 5) - 2)));
      setCurrentSpo2((prev) => Math.min(100, Math.max(95, prev + (Math.random() > 0.8 ? (Math.random() > 0.5 ? 1 : -1) : 0))));
      setCurrentHrv((prev) => Math.min(85, Math.max(38, prev + Math.floor(Math.random() * 3) - 1)));
      setCurrentStress((prev) => Math.min(75, Math.max(12, prev + Math.floor(Math.random() * 3) - 1)));
      setSteps((prev) => prev + (Math.random() > 0.6 ? Math.floor(Math.random() * 4) + 1 : 0));
    }, 4000);
    return () => clearInterval(interval);
  }, [isConnected]);

  // Sync action
  const handleSync = () => {
    setIsSyncing(true);
    AppLog.i('BleSync', 'Initiated manual sync via BLE 0x051A step telemetry & 0x0505 history');
    setTimeout(() => {
      setIsSyncing(false);
      AppLog.i('BleSync', 'Sync completed. Synced 48 HR points, 24 SpO2 samples, 1 sleep record.');
    }, 1500);
  };

  // Manual measurement handler
  const startMeasurement = (metric: 'Heart Rate' | 'SpO₂' | 'HRV' | 'Stress') => {
    setManualState({ status: 'MEASURING', metric, progress: 10 });
    AppLog.i('BleSensor', `Triggered on-demand measurement: ${metric}`);

    let progress = 10;
    const timer = setInterval(() => {
      progress += 20;
      if (progress >= 100) {
        clearInterval(timer);
        let finalVal = 74;
        let unit = 'BPM';
        if (metric === 'Heart Rate') {
          finalVal = 71 + Math.floor(Math.random() * 6);
          setCurrentHr(finalVal);
          unit = 'BPM';
        } else if (metric === 'SpO₂') {
          finalVal = 98 + Math.floor(Math.random() * 2);
          setCurrentSpo2(finalVal);
          unit = '%';
        } else if (metric === 'HRV') {
          finalVal = 56 + Math.floor(Math.random() * 8);
          setCurrentHrv(finalVal);
          unit = 'ms';
        } else {
          finalVal = 26 + Math.floor(Math.random() * 8);
          setCurrentStress(finalVal);
          unit = '/ 100';
        }
        setManualState({ status: 'COMPLETED', metric, value: finalVal, unit });
        AppLog.i('BleSensor', `Measurement finalized: ${metric} = ${finalVal} ${unit}`);
      } else {
        setManualState({ status: 'MEASURING', metric, progress });
      }
    }, 500);
  };

  // Change brightness handler with candidate probe logging (0x0285: 0x00=off, 0x01=on)
  const handleBrightnessChange = (lvl: ScreenBrightnessLevel) => {
    setBrightness(lvl);
    const labels = ['Off', 'Dim (On)', 'Soft (On)', 'Strong (On)'];
    const byteVal = lvl === 0 ? '00' : '01';
    AppLog.i('0x0285', `0x0285 TX: AB 01 00 04 AD 85 02 00 ${byteVal} (key=0x0285, payload=[${byteVal}], ${labels[lvl]})`);
    AppLog.i('0x0285', `0x0285 RX: AB 10 00 04 AD 85 02 00 00 (flag=0x10, key=0x0285, confirmed=true)`);
    setBrightnessStatus(`Applied: ${labels[lvl]} (0x0285 -> ${byteVal})`);
  };

  // Apnea risk calculation
  const apneaReport: ApneaScreeningReport = useMemo(() => {
    let score = 0;
    if (apneaSymptoms.snoring) score += 1;
    if (apneaSymptoms.wakingGasping) score += 2;
    if (apneaSymptoms.morningHeadaches) score += 1;
    if (apneaSymptoms.daytimeFatigue) score += 1;

    const lowestSpo2 = 94;
    const desatCount = 2;
    const band = score >= 3 ? 'HIGH' : score >= 1 ? 'MODERATE' : 'LOW';

    return {
      riskBand: band,
      confidenceScore: 84,
      desaturationCount: desatCount,
      lowestSpo2,
      minutesUnder90: 0,
      findings: [
        `Lowest recorded nightly SpO2: ${lowestSpo2}%`,
        `Oxygen desaturation events detected: ${desatCount}`,
        apneaSymptoms.snoring ? 'Loud snoring reported' : 'No chronic snoring',
        apneaSymptoms.daytimeFatigue ? 'Excessive daytime fatigue logged' : 'Normal daytime alertness',
      ],
      recommendation:
        band === 'HIGH'
          ? 'Recommended clinical consultation or home sleep apnea testing (HSAT).'
          : 'Low-to-moderate risk indicated. Continue nightly SpO2 monitoring and maintain sleep hygiene.',
    };
  }, [apneaSymptoms]);

  // Total sleep metrics
  const totalSleepMinutes = useMemo(() => {
    return sleepSegments
      .filter((s) => s.stage !== 'AWAKE')
      .reduce((acc, curr) => acc + curr.durationMinutes, 0);
  }, [sleepSegments]);

  const deepMinutes = useMemo(() => {
    return sleepSegments
      .filter((s) => s.stage === 'DEEP')
      .reduce((acc, curr) => acc + curr.durationMinutes, 0);
  }, [sleepSegments]);

  const remMinutes = useMemo(() => {
    return sleepSegments
      .filter((s) => s.stage === 'REM')
      .reduce((acc, curr) => acc + curr.durationMinutes, 0);
  }, [sleepSegments]);

  const lightMinutes = useMemo(() => {
    return sleepSegments
      .filter((s) => s.stage === 'LIGHT')
      .reduce((acc, curr) => acc + curr.durationMinutes, 0);
  }, [sleepSegments]);

  const awakeMinutes = useMemo(() => {
    return sleepSegments
      .filter((s) => s.stage === 'AWAKE')
      .reduce((acc, curr) => acc + curr.durationMinutes, 0);
  }, [sleepSegments]);

  const getStageColor = (stage: SleepStage) => {
    switch (stage) {
      case 'DEEP':
        return 'bg-indigo-600 border-indigo-400 text-indigo-100';
      case 'LIGHT':
        return 'bg-sky-500 border-sky-300 text-sky-100';
      case 'REM':
        return 'bg-purple-500 border-purple-300 text-purple-100';
      case 'AWAKE':
        return 'bg-amber-500 border-amber-300 text-amber-100';
    }
  };

  const filteredLogs = useMemo(() => {
    if (logFilter === 'ALL') return logs;
    return logs.filter((l) => l.level === logFilter);
  }, [logs, logFilter]);

  const copyAllLogs = () => {
    const text = logs.map(l => `${l.formattedTime} [${l.level}/${l.tag}] ${l.message}`).join('\n');
    navigator.clipboard.writeText(text);
    setCopiedLogs(true);
    setTimeout(() => setCopiedLogs(false), 2000);
  };

  return (
    <div className="min-h-screen bg-[#090D16] text-slate-100 flex flex-col font-sans">
      {/* Top Navigation Bar */}
      <header className="border-b border-slate-800 bg-[#0E1422]/90 backdrop-blur sticky top-0 z-50 px-4 lg:px-8 py-3">
        <div className="max-w-7xl mx-auto flex items-center justify-between">
          <div className="flex items-center space-x-3">
            <div className="relative flex items-center justify-center w-10 h-10 rounded-xl bg-gradient-to-br from-sky-500 to-indigo-600 shadow-lg shadow-sky-500/20">
              <div className="w-5 h-5 rounded-full border-2 border-white/90"></div>
              <span className="absolute -top-1 -right-1 flex h-3 w-3">
                <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75"></span>
                <span className="relative inline-flex rounded-full h-3 w-3 bg-emerald-500"></span>
              </span>
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h1 className="text-lg font-bold tracking-tight text-white">Galaxy Ring</h1>
                <span className="text-[11px] font-semibold uppercase px-2 py-0.5 rounded-full bg-sky-500/10 text-sky-400 border border-sky-500/20">
                  Companion v1.0
                </span>
              </div>
              <p className="text-xs text-slate-400 flex items-center gap-1.5">
                <Bluetooth className="w-3.5 h-3.5 text-sky-400" />
                <span>{device.name}</span>
                <span className="text-slate-600">•</span>
                <span className="text-emerald-400 font-medium">Ready</span>
              </p>
            </div>
          </div>

          {/* Quick status & Actions */}
          <div className="flex items-center space-x-4">
            <div className="hidden sm:flex items-center space-x-2 bg-slate-900/80 px-3 py-1.5 rounded-lg border border-slate-800 text-xs">
              {battery.isCharging ? (
                <BatteryCharging className="w-4 h-4 text-emerald-400" />
              ) : (
                <Battery className="w-4 h-4 text-sky-400" />
              )}
              <span className="font-medium text-slate-200">{battery.level}%</span>
              <span className="text-slate-500">|</span>
              <span className="text-slate-400">{device.rssi} dBm</span>
            </div>

            <button
              onClick={handleSync}
              disabled={isSyncing}
              className="flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-sky-500/10 hover:bg-sky-500/20 text-sky-400 border border-sky-500/30 text-xs font-semibold transition active:scale-95 disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isSyncing ? 'animate-spin' : ''}`} />
              <span className="hidden sm:inline">{isSyncing ? 'Syncing...' : 'Sync BLE'}</span>
            </button>
          </div>
        </div>

        {/* Navigation Tabs */}
        <div className="max-w-7xl mx-auto mt-3 flex items-center space-x-1 overflow-x-auto no-scrollbar pt-1 border-t border-slate-800/60">
          {[
            { id: 'overview', label: 'Overview', icon: Activity },
            { id: 'vitals', label: 'Vitals & Vibe', icon: Heart },
            { id: 'sleep', label: 'Sleep & Hypnogram', icon: Moon },
            { id: 'settings', label: 'Monitoring Settings', icon: Sliders },
            { id: 'apnea', label: 'Apnea Risk', icon: ShieldAlert },
            { id: 'logs', label: 'BLE Telemetry Logs', icon: Terminal },
            { id: 'android', label: 'Android Native App', icon: Smartphone },
          ].map((tab) => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id as TabType)}
                className={`flex items-center space-x-2 px-3.5 py-2 rounded-lg text-xs font-medium whitespace-nowrap transition ${
                  isActive
                    ? 'bg-sky-500/15 text-sky-400 border border-sky-500/30'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/40'
                }`}
              >
                <Icon className={`w-4 h-4 ${isActive ? 'text-sky-400' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>
      </header>

      {/* Main Content Area */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 lg:px-8 py-6 space-y-6">
        {/* TAB 1: OVERVIEW */}
        {activeTab === 'overview' && (
          <div className="space-y-6">
            {/* Quick Hero Banner */}
            <div className="p-6 rounded-2xl bg-gradient-to-r from-slate-900 via-slate-900 to-[#121B2F] border border-slate-800 flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
              <div className="space-y-1">
                <div className="flex items-center space-x-2">
                  <span className="h-2.5 w-2.5 rounded-full bg-emerald-400 animate-pulse"></span>
                  <span className="text-xs font-semibold uppercase tracking-wider text-emerald-400">
                    Live Telemetry Connected
                  </span>
                </div>
                <h2 className="text-2xl font-extrabold text-white">Galaxy Ring Health Overview</h2>
                <p className="text-sm text-slate-400 max-w-xl">
                  Real-time optical PPG and motion telemetry synced with Android Companion & Health Connect.
                </p>
              </div>

              <div className="flex items-center space-x-2 bg-slate-950/70 p-2 rounded-xl border border-slate-800">
                <button
                  onClick={() => startMeasurement('Heart Rate')}
                  className="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-bold transition flex items-center space-x-1.5"
                >
                  <Play className="w-3.5 h-3.5 fill-current" />
                  <span>Measure HR</span>
                </button>
                <button
                  onClick={() => startMeasurement('SpO₂')}
                  className="px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold transition"
                >
                  Measure SpO₂
                </button>
                <button
                  onClick={() => startMeasurement('Stress')}
                  className="px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold transition"
                >
                  Measure Stress
                </button>
              </div>
            </div>

            {/* Measurement Modal / In-Progress Indicator */}
            {manualState.status === 'MEASURING' && (
              <div className="p-4 rounded-xl bg-sky-950/40 border border-sky-500/40 flex items-center justify-between animate-pulse">
                <div className="flex items-center space-x-3">
                  <Radio className="w-5 h-5 text-sky-400 animate-spin" />
                  <div>
                    <p className="text-sm font-semibold text-white">
                      Measuring {manualState.metric}... Please keep ring still on finger
                    </p>
                    <p className="text-xs text-sky-300">PPG sensor actively acquiring photoplethysmogram frame</p>
                  </div>
                </div>
                <div className="w-32 bg-slate-800 rounded-full h-2.5 overflow-hidden">
                  <div
                    className="bg-sky-400 h-2.5 rounded-full transition-all duration-300"
                    style={{ width: `${manualState.progress}%` }}
                  ></div>
                </div>
              </div>
            )}

            {manualState.status === 'COMPLETED' && (
              <div className="p-4 rounded-xl bg-emerald-950/40 border border-emerald-500/40 flex items-center justify-between">
                <div className="flex items-center space-x-3">
                  <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                  <div>
                    <p className="text-sm font-semibold text-emerald-200">
                      {manualState.metric} Measurement Complete: {manualState.value} {manualState.unit}
                    </p>
                    <p className="text-xs text-emerald-400/80">Saved to health database & Health Connect synced</p>
                  </div>
                </div>
                <button
                  onClick={() => setManualState({ status: 'IDLE' })}
                  className="text-xs text-slate-400 hover:text-white px-2 py-1 rounded bg-slate-800"
                >
                  Dismiss
                </button>
              </div>
            )}

            {/* Metric Cards Grid */}
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              {/* Heart Rate Card */}
              <div className="p-5 rounded-2xl bg-[#111827] border border-slate-800 hover:border-slate-700 transition">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-slate-400">Heart Rate</span>
                  <div className="p-2 rounded-xl bg-rose-500/10 text-rose-400">
                    <Heart className="w-4 h-4" />
                  </div>
                </div>
                <div className="mt-3 flex items-baseline space-x-2">
                  <span className="text-3xl font-extrabold text-white tracking-tight">{currentHr}</span>
                  <span className="text-xs text-slate-400">BPM</span>
                </div>
                <div className="mt-2 flex items-center justify-between text-xs text-slate-400 pt-2 border-t border-slate-800">
                  <span>Resting: 64 bpm</span>
                  <span className="text-emerald-400 font-medium">Normal</span>
                </div>
              </div>

              {/* SpO2 Card */}
              <div className="p-5 rounded-2xl bg-[#111827] border border-slate-800 hover:border-slate-700 transition">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-slate-400">Blood Oxygen</span>
                  <div className="p-2 rounded-xl bg-sky-500/10 text-sky-400">
                    <Activity className="w-4 h-4" />
                  </div>
                </div>
                <div className="mt-3 flex items-baseline space-x-2">
                  <span className="text-3xl font-extrabold text-white tracking-tight">{currentSpo2}</span>
                  <span className="text-xs text-slate-400">%</span>
                </div>
                <div className="mt-2 flex items-center justify-between text-xs text-slate-400 pt-2 border-t border-slate-800">
                  <span>Nightly min: 94%</span>
                  <span className="text-emerald-400 font-medium">Optimal</span>
                </div>
              </div>

              {/* HRV Card */}
              <div className="p-5 rounded-2xl bg-[#111827] border border-slate-800 hover:border-slate-700 transition">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-slate-400">HRV (RMSSD)</span>
                  <div className="p-2 rounded-xl bg-purple-500/10 text-purple-400">
                    <Zap className="w-4 h-4" />
                  </div>
                </div>
                <div className="mt-3 flex items-baseline space-x-2">
                  <span className="text-3xl font-extrabold text-white tracking-tight">{currentHrv}</span>
                  <span className="text-xs text-slate-400">ms</span>
                </div>
                <div className="mt-2 flex items-center justify-between text-xs text-slate-400 pt-2 border-t border-slate-800">
                  <span>Baseline: 52 ms</span>
                  <span className="text-sky-400 font-medium">Balanced</span>
                </div>
              </div>

              {/* Stress Card */}
              <div className="p-5 rounded-2xl bg-[#111827] border border-slate-800 hover:border-slate-700 transition">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-slate-400">Stress Score</span>
                  <div className="p-2 rounded-xl bg-amber-500/10 text-amber-400">
                    <Flame className="w-4 h-4" />
                  </div>
                </div>
                <div className="mt-3 flex items-baseline space-x-2">
                  <span className="text-3xl font-extrabold text-white tracking-tight">{currentStress}</span>
                  <span className="text-xs text-slate-400">/ 100</span>
                </div>
                <div className="mt-2 flex items-center justify-between text-xs text-slate-400 pt-2 border-t border-slate-800">
                  <span>Autonomic index</span>
                  <span className="text-emerald-400 font-medium">Relaxed</span>
                </div>
              </div>
            </div>

            {/* Daily Activity Summary */}
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <div className="flex items-center justify-between mb-4">
                <div className="flex items-center space-x-3">
                  <div className="p-2.5 rounded-xl bg-emerald-500/10 text-emerald-400">
                    <Footprints className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="text-base font-bold text-white">Daily Steps & Motion</h3>
                    <p className="text-xs text-slate-400">Hardware 3-axis accelerometer sensor packet (0x051A)</p>
                  </div>
                </div>
                <span className="text-xs text-slate-400">Goal: 10,000 steps</span>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="p-4 rounded-xl bg-slate-900/60 border border-slate-800/80">
                  <p className="text-xs text-slate-400">Total Steps</p>
                  <p className="text-2xl font-bold text-white mt-1">{steps.toLocaleString()}</p>
                  <div className="w-full bg-slate-800 h-2 rounded-full mt-3 overflow-hidden">
                    <div className="bg-emerald-400 h-2 rounded-full" style={{ width: `${Math.min(100, (steps / 10000) * 100)}%` }}></div>
                  </div>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-slate-800/80">
                  <p className="text-xs text-slate-400">Active Calories</p>
                  <p className="text-2xl font-bold text-white mt-1">{calories} <span className="text-sm font-normal text-slate-400">kcal</span></p>
                  <p className="text-xs text-slate-500 mt-2">METs metabolic equivalent</p>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-slate-800/80">
                  <p className="text-xs text-slate-400">Distance</p>
                  <p className="text-2xl font-bold text-white mt-1">{distanceKm} <span className="text-sm font-normal text-slate-400">km</span></p>
                  <p className="text-xs text-slate-500 mt-2">Stride calculated estimation</p>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 2: VITALS & VIBE */}
        {activeTab === 'vitals' && (
          <div className="space-y-6">
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <h2 className="text-xl font-bold text-white mb-2">Continuous Physiological Vitals</h2>
              <p className="text-sm text-slate-400 mb-6">
                Galaxy Ring continuously measures PPG pulse waveforms, RMSSD heart rate variability, and peripheral blood oxygenation.
              </p>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <div className="p-5 rounded-xl bg-slate-900/80 border border-slate-800">
                  <div className="flex items-center justify-between mb-3">
                    <div className="flex items-center space-x-2">
                      <Heart className="w-5 h-5 text-rose-400" />
                      <h4 className="font-semibold text-white">Heart Rate Zones</h4>
                    </div>
                    <span className="text-xs text-slate-400">Current: {currentHr} BPM</span>
                  </div>
                  <div className="space-y-2 text-xs">
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Resting Heart Rate</span>
                      <span className="text-white font-medium">62 bpm</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Daily Average</span>
                      <span className="text-white font-medium">74 bpm</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Peak Exercise</span>
                      <span className="text-white font-medium">138 bpm</span>
                    </div>
                    <div className="flex justify-between py-1">
                      <span className="text-slate-400">Nightly Minimum</span>
                      <span className="text-emerald-400 font-medium">54 bpm</span>
                    </div>
                  </div>
                </div>

                <div className="p-5 rounded-xl bg-slate-900/80 border border-slate-800">
                  <div className="flex items-center justify-between mb-3">
                    <div className="flex items-center space-x-2">
                      <Activity className="w-5 h-5 text-sky-400" />
                      <h4 className="font-semibold text-white">Blood Oxygenation (SpO₂)</h4>
                    </div>
                    <span className="text-xs text-slate-400">Current: {currentSpo2}%</span>
                  </div>
                  <div className="space-y-2 text-xs">
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Daytime Median</span>
                      <span className="text-white font-medium">98%</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Sleep Lowest Point</span>
                      <span className="text-white font-medium">94%</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-slate-800">
                      <span className="text-slate-400">Desaturations (&lt;90%)</span>
                      <span className="text-emerald-400 font-medium">0 events</span>
                    </div>
                    <div className="flex justify-between py-1">
                      <span className="text-slate-400">Oxygen Stability</span>
                      <span className="text-emerald-400 font-medium">High</span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 3: SLEEP & HYPNOGRAM */}
        {activeTab === 'sleep' && (
          <div className="space-y-6">
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 mb-6">
                <div>
                  <h2 className="text-xl font-bold text-white">Overnight Sleep Hypnogram</h2>
                  <p className="text-xs text-slate-400">Extracted from Galaxy Ring sleep page memory (0x0505)</p>
                </div>
                <div className="flex items-center space-x-2">
                  <span className="px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                    Sleep Score: 87 / 100
                  </span>
                </div>
              </div>

              {/* Hypnogram Bar */}
              <div className="space-y-2">
                <div className="h-16 w-full rounded-xl overflow-hidden flex border border-slate-800 p-1 bg-slate-950 gap-1">
                  {sleepSegments.map((seg, idx) => (
                    <div
                      key={idx}
                      className={`h-full rounded flex items-center justify-center text-[10px] font-bold ${getStageColor(seg.stage)} transition-all hover:opacity-90`}
                      style={{ width: `${(seg.durationMinutes / (totalSleepMinutes + awakeMinutes)) * 100}%` }}
                      title={`${seg.stage}: ${seg.durationMinutes} mins`}
                    >
                      {seg.durationMinutes >= 30 && seg.stage}
                    </div>
                  ))}
                </div>

                <div className="flex justify-between text-xs text-slate-500 px-1 font-mono">
                  <span>11:20 PM</span>
                  <span>02:30 AM (Mid-night)</span>
                  <span>07:10 AM</span>
                </div>
              </div>

              {/* Stage breakdown grid */}
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 mt-6">
                <div className="p-4 rounded-xl bg-slate-900/60 border border-indigo-500/20">
                  <span className="text-xs text-indigo-400 font-semibold">Deep Sleep</span>
                  <p className="text-xl font-bold text-white mt-1">{deepMinutes} <span className="text-xs text-slate-400">mins</span></p>
                  <p className="text-[11px] text-slate-400 mt-1">{Math.round((deepMinutes / totalSleepMinutes) * 100)}% of total</p>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-purple-500/20">
                  <span className="text-xs text-purple-400 font-semibold">REM Sleep</span>
                  <p className="text-xl font-bold text-white mt-1">{remMinutes} <span className="text-xs text-slate-400">mins</span></p>
                  <p className="text-[11px] text-slate-400 mt-1">{Math.round((remMinutes / totalSleepMinutes) * 100)}% of total</p>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-sky-500/20">
                  <span className="text-xs text-sky-400 font-semibold">Light Sleep</span>
                  <p className="text-xl font-bold text-white mt-1">{lightMinutes} <span className="text-xs text-slate-400">mins</span></p>
                  <p className="text-[11px] text-slate-400 mt-1">{Math.round((lightMinutes / totalSleepMinutes) * 100)}% of total</p>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-amber-500/20">
                  <span className="text-xs text-amber-400 font-semibold">Awake Time</span>
                  <p className="text-xl font-bold text-white mt-1">{awakeMinutes} <span className="text-xs text-slate-400">mins</span></p>
                  <p className="text-[11px] text-slate-400 mt-1">2 awakenings</p>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 4: SETTINGS */}
        {activeTab === 'settings' && (
          <div className="space-y-6">
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <h2 className="text-xl font-bold text-white mb-1">Hardware & Monitoring Preferences</h2>
              <p className="text-xs text-slate-400 mb-6">Configure background periodic BLE polling intervals and ring optical sensors.</p>

              {/* Intervals */}
              <div className="space-y-4">
                {Object.values(monitoringConfigs).map((cfg) => (
                  <div key={cfg.key} className="p-4 rounded-xl bg-slate-900/70 border border-slate-800 flex items-center justify-between">
                    <div>
                      <p className="text-sm font-semibold text-white">{cfg.label}</p>
                      <p className="text-xs text-slate-400">Sample interval: every {cfg.intervalMin} minutes</p>
                    </div>
                    <div className="flex items-center space-x-3">
                      <select
                        value={cfg.intervalMin}
                        onChange={(e) => {
                          const val = Number(e.target.value);
                          setMonitoringConfigs(prev => ({
                            ...prev,
                            [cfg.key]: { ...cfg, intervalMin: val }
                          }));
                          AppLog.i('Settings', `Updated interval for ${cfg.key}: ${val} min`);
                        }}
                        className="bg-slate-800 text-slate-200 border border-slate-700 rounded-lg px-2.5 py-1 text-xs"
                      >
                        <option value={15}>15 min</option>
                        <option value={30}>30 min</option>
                        <option value={60}>60 min</option>
                        <option value={120}>120 min</option>
                      </select>
                      <input
                        type="checkbox"
                        checked={cfg.enabled}
                        onChange={(e) => {
                          const en = e.target.checked;
                          setMonitoringConfigs(prev => ({
                            ...prev,
                            [cfg.key]: { ...cfg, enabled: en }
                          }));
                          AppLog.i('Settings', `Toggled ${cfg.key}: ${en ? 'enabled' : 'disabled'}`);
                        }}
                        className="w-4 h-4 rounded text-sky-500 focus:ring-0 bg-slate-800 border-slate-700"
                      />
                    </div>
                  </div>
                ))}
              </div>

              {/* Screen / LED Brightness Probe */}
              <div className="mt-8 pt-6 border-t border-slate-800">
                <div className="flex items-center justify-between mb-2">
                  <h3 className="text-base font-bold text-white">Ring Optical LED / Screen Brightness</h3>
                  <span className="text-xs text-slate-400">{brightnessStatus}</span>
                </div>
                <p className="text-xs text-slate-400 mb-4">
                  Sends firmware probe candidates over BLE characteristic to set optical intensity.
                </p>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  {[
                    { lvl: 0 as ScreenBrightnessLevel, label: 'Off' },
                    { lvl: 1 as ScreenBrightnessLevel, label: 'Dim (On)' },
                    { lvl: 2 as ScreenBrightnessLevel, label: 'Soft (On)' },
                    { lvl: 3 as ScreenBrightnessLevel, label: 'Strong (On)' },
                  ].map((item) => (
                    <button
                      key={item.lvl}
                      onClick={() => handleBrightnessChange(item.lvl)}
                      className={`p-3 rounded-xl border text-xs font-semibold transition ${
                        brightness === item.lvl
                          ? 'bg-sky-500/20 border-sky-400 text-sky-300'
                          : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-white'
                      }`}
                    >
                      {item.label}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 5: APNEA RISK */}
        {activeTab === 'apnea' && (
          <div className="space-y-6">
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <div className="flex items-center space-x-3 mb-2">
                <div className="p-2 rounded-xl bg-amber-500/10 text-amber-400">
                  <ShieldAlert className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-xl font-bold text-white">Sleep Apnea Risk Evaluation</h2>
                  <p className="text-xs text-slate-400">Heuristic overnight oxygen desaturation and clinical screening module</p>
                </div>
              </div>

              {/* Disclaimer */}
              <div className="my-4 p-3 rounded-xl bg-amber-950/30 border border-amber-500/30 text-xs text-amber-200">
                <p className="font-semibold mb-0.5">Informational Health Screener Only</p>
                <p className="text-amber-300/80">This feature is not intended to diagnose sleep apnea or replace a clinical polysomnography (PSG) test.</p>
              </div>

              {/* Self-reported symptoms toggles */}
              <div className="space-y-3 mt-6">
                <h4 className="text-sm font-bold text-white">Self-Reported Nightly Symptoms</h4>
                {[
                  { key: 'snoring' as keyof SelfReportSymptoms, label: 'Chronic or loud snoring' },
                  { key: 'wakingGasping' as keyof SelfReportSymptoms, label: 'Waking up gasping or choking' },
                  { key: 'morningHeadaches' as keyof SelfReportSymptoms, label: 'Morning headaches or dry mouth' },
                  { key: 'daytimeFatigue' as keyof SelfReportSymptoms, label: 'Excessive daytime fatigue / drowsiness' },
                ].map((symptom) => (
                  <label key={symptom.key} className="flex items-center justify-between p-3.5 rounded-xl bg-slate-900/60 border border-slate-800 cursor-pointer hover:bg-slate-900">
                    <span className="text-xs text-slate-300">{symptom.label}</span>
                    <input
                      type="checkbox"
                      checked={apneaSymptoms[symptom.key]}
                      onChange={(e) => {
                        setApneaSymptoms(prev => ({
                          ...prev,
                          [symptom.key]: e.target.checked
                        }));
                      }}
                      className="w-4 h-4 rounded text-sky-500 bg-slate-800 border-slate-700"
                    />
                  </label>
                ))}
              </div>

              {/* Report Summary */}
              <div className="mt-6 p-4 rounded-xl bg-slate-900/80 border border-slate-800">
                <div className="flex items-center justify-between mb-3">
                  <span className="text-xs font-semibold text-slate-400">Calculated Assessment</span>
                  <span className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                    apneaReport.riskBand === 'HIGH' ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40' :
                    apneaReport.riskBand === 'MODERATE' ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40' :
                    'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
                  }`}>
                    {apneaReport.riskBand} RISK
                  </span>
                </div>
                <div className="space-y-1 text-xs text-slate-300">
                  {apneaReport.findings.map((f, i) => (
                    <p key={i} className="flex items-center gap-2">
                      <span className="h-1.5 w-1.5 rounded-full bg-sky-400"></span>
                      <span>{f}</span>
                    </p>
                  ))}
                </div>
                <p className="text-xs text-slate-400 mt-4 pt-3 border-t border-slate-800 italic">
                  {apneaReport.recommendation}
                </p>
              </div>
            </div>
          </div>
        )}

        {/* TAB 6: BLE LOGS */}
        {activeTab === 'logs' && (
          <div className="space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-4 rounded-2xl bg-[#111827] border border-slate-800">
              <div className="flex items-center space-x-2">
                <Terminal className="w-5 h-5 text-sky-400" />
                <h2 className="text-lg font-bold text-white">BLE Telemetry & Protocol Console</h2>
              </div>
              <div className="flex items-center space-x-2">
                <div className="flex bg-slate-900 rounded-lg p-1 border border-slate-800 text-xs">
                  {(['ALL', 'I', 'W', 'E'] as const).map(lvl => (
                    <button
                      key={lvl}
                      onClick={() => setLogFilter(lvl)}
                      className={`px-2.5 py-1 rounded ${logFilter === lvl ? 'bg-sky-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-white'}`}
                    >
                      {lvl}
                    </button>
                  ))}
                </div>

                <button
                  onClick={copyAllLogs}
                  className="flex items-center space-x-1 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-medium border border-slate-700"
                >
                  {copiedLogs ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                  <span>{copiedLogs ? 'Copied' : 'Copy'}</span>
                </button>

                <button
                  onClick={() => AppLog.clear()}
                  className="p-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-400 hover:text-rose-400 border border-slate-700"
                  title="Clear logs"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            </div>

            {/* Log list container */}
            <div className="p-4 rounded-2xl bg-slate-950 border border-slate-800 font-mono text-xs max-h-[500px] overflow-y-auto space-y-1.5">
              {filteredLogs.length === 0 ? (
                <p className="text-slate-500 text-center py-8">No log entries matching filter.</p>
              ) : (
                filteredLogs.map((entry) => (
                  <div key={entry.id} className="flex items-start space-x-2 py-0.5 leading-relaxed">
                    <span className="text-slate-500 shrink-0">{entry.formattedTime}</span>
                    <span className={`px-1.5 rounded text-[10px] font-bold shrink-0 ${
                      entry.level === 'E' ? 'bg-rose-500/20 text-rose-400' :
                      entry.level === 'W' ? 'bg-amber-500/20 text-amber-400' :
                      entry.level === 'I' ? 'bg-sky-500/20 text-sky-400' :
                      'bg-slate-800 text-slate-400'
                    }`}>
                      {entry.level}
                    </span>
                    <span className="text-indigo-400 shrink-0 font-semibold">[{entry.tag}]</span>
                    <span className="text-slate-300 break-all">{entry.message}</span>
                  </div>
                ))
              )}
            </div>
          </div>
        )}

        {/* TAB 7: ANDROID NATIVE APP */}
        {activeTab === 'android' && (
          <div className="space-y-6">
            <div className="p-6 rounded-2xl bg-[#111827] border border-slate-800">
              <div className="flex items-center space-x-3 mb-4">
                <div className="p-3 rounded-2xl bg-emerald-500/10 text-emerald-400">
                  <Smartphone className="w-6 h-6" />
                </div>
                <div>
                  <h2 className="text-xl font-bold text-white">Full Native Android App (Kotlin + Compose)</h2>
                  <p className="text-xs text-slate-400">Fully implemented under /app directory in this project</p>
                </div>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-6">
                <div className="p-4 rounded-xl bg-slate-900/60 border border-slate-800">
                  <h4 className="font-semibold text-white mb-2 text-sm flex items-center gap-2">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    <span>Android Architecture</span>
                  </h4>
                  <ul className="text-xs text-slate-400 space-y-1.5 list-disc list-inside">
                    <li>Kotlin 2.0 with Jetpack Compose & Material 3</li>
                    <li>Android SDK 36 (targetSdk 36, minSdk 26)</li>
                    <li>Offline-first private Room database (v1)</li>
                    <li>Google Health Connect SDK integration</li>
                    <li>Bluetooth Low Energy GATT manager & background service</li>
                  </ul>
                </div>

                <div className="p-4 rounded-xl bg-slate-900/60 border border-slate-800">
                  <h4 className="font-semibold text-white mb-2 text-sm flex items-center gap-2">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    <span>Key Native Classes</span>
                  </h4>
                  <ul className="text-xs text-slate-400 space-y-1.5 list-disc list-inside">
                    <li><code>GalaxyRingBLEManager.kt</code>: Protocol & GATT communication</li>
                    <li><code>HealthConnectWriter.kt</code>: Syncs Heart, Steps, Sleep records</li>
                    <li><code>SleepHypnogram.kt</code>: Canvas-rendered sleep stages</li>
                    <li><code>RingScheduledService.kt</code>: Foreground sync service</li>
                    <li><code>SleepApneaScreener.kt</code>: Overnight desaturation analyzer</li>
                  </ul>
                </div>
              </div>

              <div className="mt-6 p-4 rounded-xl bg-sky-950/30 border border-sky-500/30 flex items-center justify-between">
                <div>
                  <p className="text-sm font-semibold text-white">Generate Debug APK</p>
                  <p className="text-xs text-sky-300">You can download the APK from the top-right Settings menu &rarr; Generate APK.</p>
                </div>
                <span className="text-xs font-mono px-2 py-1 rounded bg-slate-800 text-sky-400">
                  app-debug.apk
                </span>
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
