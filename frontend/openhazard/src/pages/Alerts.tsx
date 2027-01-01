import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { apiClient } from '../api/client';
import type { AlertItem, HazardType, RiskLevel } from '../types';
import { RiskBadge } from '../components/RiskBadge';
import { ErrorBanner } from '../components/ErrorBanner';
import { formatRelativeTime, isWithinHours } from '../utils/timeUtils';
import { Bell, Flame, CloudRain, Wind, AlertTriangle, CheckCircle2 } from 'lucide-react';

const ACTIVE_WINDOW_HOURS = 24;

const HAZARD_CONFIG: Record<HazardType, { title: string; icon: React.ReactNode }> = {
  HEAT: { title: 'EXTREME HEAT ALERT', icon: <Flame className="w-5 h-5 shrink-0" /> },
  FLOOD: { title: 'FLASH FLOOD & RAINFALL ALERT', icon: <CloudRain className="w-5 h-5 shrink-0" /> },
  RAINFALL: { title: 'HEAVY RAINFALL ALERT', icon: <CloudRain className="w-5 h-5 shrink-0" /> },
  AIR_QUALITY: { title: 'AIR QUALITY WARNING', icon: <Wind className="w-5 h-5 shrink-0" /> },
  OVERALL: { title: 'OVERALL ENVIRONMENTAL RISK', icon: <AlertTriangle className="w-5 h-5 shrink-0" /> },
};

const SEVERITY_ICON_STYLES: Record<RiskLevel, string> = {
  UNKNOWN: 'bg-slate-50 border-slate-200 text-slate-500',
  CRITICAL: 'bg-rose-50 border-rose-200 text-rose-600',
  HIGH: 'bg-orange-50 border-orange-200 text-orange-600',
  MODERATE: 'bg-yellow-50 border-yellow-200 text-yellow-600',
  LOW: 'bg-emerald-50 border-emerald-200 text-emerald-600',
};

const DEFAULT_HAZARD = HAZARD_CONFIG.OVERALL;

interface AlertRowProps {
  alert: AlertItem;
  isHistorical: boolean;
}

const AlertRow: React.FC<AlertRowProps> = ({ alert, isHistorical }) => {
  const hazard = HAZARD_CONFIG[alert.hazardType] ?? DEFAULT_HAZARD;
  const iconStyle = SEVERITY_ICON_STYLES[alert.severity] ?? SEVERITY_ICON_STYLES.LOW;

  return (
    <div className="p-4 flex items-start justify-between gap-4 hover:bg-slate-50/60 transition-colors">
      <div className="flex items-start gap-3">
        <div className={`p-2 border rounded-lg mt-0.5 ${iconStyle}`}>
          {hazard.icon}
        </div>
        <div>
          <p className="font-bold text-slate-900 text-sm sm:text-base">
            {alert.locationName} — {hazard.title}
          </p>
          <p className="text-xs sm:text-sm text-slate-600 mt-0.5">{alert.message}</p>
          <p className="text-[11px] text-slate-500 mt-1">
            {formatRelativeTime(alert.createdAt)} · {new Date(alert.createdAt).toLocaleString()}
          </p>
        </div>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        {isHistorical && (
          <span className="px-2 py-0.5 rounded-full text-[11px] font-medium bg-slate-100 text-slate-600 border border-slate-200">
            Historical
          </span>
        )}
        <RiskBadge level={alert.severity} />
      </div>
    </div>
  );
};

export const Alerts: React.FC = () => {
  const [alerts, setAlerts] = useState<AlertItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchAlerts = useCallback(() => {
    setLoading(true);
    setError(null);

    apiClient
      .getAlerts()
      .then((data) => setAlerts(data))
      .catch(() => {
        setError('Live alert feed temporarily unavailable — please retry in a moment.');
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    fetchAlerts();

    const sse = apiClient.subscribeToLiveAlerts((newAlert) => {
      setAlerts((prev) => [newAlert, ...prev]);
    });

    return () => sse.close();
  }, [fetchAlerts]);

  const { activeAlerts, historicalAlerts } = useMemo(() => {
    const active: AlertItem[] = [];
    const historical: AlertItem[] = [];

    for (const alert of alerts) {
      if (isWithinHours(alert.createdAt, ACTIVE_WINDOW_HOURS)) {
        active.push(alert);
      } else {
        historical.push(alert);
      }
    }

    return { activeAlerts: active, historicalAlerts: historical };
  }, [alerts]);

  return (
    <div className="space-y-8 max-w-4xl mx-auto">
      <div className="flex items-center gap-3">
        <Bell className="w-8 h-8 text-rose-500" />
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Environmental Hazard Alerts</h1>
          <p className="text-xs text-slate-500">Live SSE push updates from OpenHazard Risk Engine</p>
        </div>
      </div>

      {error && <ErrorBanner message={error} onRetry={fetchAlerts} />}

      {/* Active Alerts */}
      <section className="space-y-3">
        <h2 className="text-xs font-bold uppercase tracking-wider text-slate-700">
          Active Alerts (Last {ACTIVE_WINDOW_HOURS} Hours)
        </h2>

        <div className="bg-white rounded-xl shadow-sm border border-slate-200 divide-y divide-slate-100 overflow-hidden">
          {loading ? (
            <div className="p-6 text-center text-sm text-slate-500">Loading alert feed...</div>
          ) : activeAlerts.length === 0 ? (
            <div className="p-6 flex items-center gap-3 bg-emerald-50/70 text-emerald-800 text-sm">
              <CheckCircle2 className="w-5 h-5 text-emerald-600 shrink-0" />
              <span>
                No active hazard alerts right now. Check the monitored locations overview for current environmental data availability.
              </span>
            </div>
          ) : (
            activeAlerts.map((alert) => (
              <AlertRow key={alert.id} alert={alert} isHistorical={false} />
            ))
          )}
        </div>
      </section>

      {/* Historical / Resolved Alerts */}
      {!loading && historicalAlerts.length > 0 && (
        <section className="space-y-3">
          <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">
            Historical / Resolved Events ({historicalAlerts.length})
          </h2>

          <div className="bg-white rounded-xl shadow-sm border border-slate-200 divide-y divide-slate-100 overflow-hidden opacity-85">
            {historicalAlerts.map((alert) => (
              <AlertRow key={alert.id} alert={alert} isHistorical />
            ))}
          </div>
        </section>
      )}
    </div>
  );
};