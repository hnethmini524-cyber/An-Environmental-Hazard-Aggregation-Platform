import React, { useCallback, useEffect, useState } from 'react';
import { useParams, Link, useSearchParams } from 'react-router-dom';
import { apiClient } from '../api/client';
import type { LocationDetail } from '../types';
import { RiskBadge } from '../components/RiskBadge';
import { AiAdvisoryCard } from '../components/AiAdvisoryCard';
import { ErrorBanner } from '../components/ErrorBanner';
import { formatRelativeTime, formatShortTime } from '../utils/timeUtils';
import { LineChart, Line, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { ArrowLeft, Thermometer, Droplets, CloudRain } from 'lucide-react';

export const LocationDetails: React.FC = () => {
  const { name } = useParams<{ name: string }>();
  const [searchParams] = useSearchParams();
  const latParam = searchParams.get('lat');
  const lonParam = searchParams.get('lon');

  const [data, setData] = useState<LocationDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchLocation = useCallback(() => {
    if (!name) return;

    setLoading(true);
    setError(null);

    const request =
      latParam && lonParam
        ? apiClient.exploreLocation(name, parseFloat(latParam), parseFloat(lonParam))
        : apiClient.getLocationDetails(name);

    request
      .then((res) => setData(res))
      .catch(() => {
        setError('Live telemetry temporarily unavailable — please retry in a moment.');
      })
      .finally(() => setLoading(false));
  }, [name, latParam, lonParam]);

  useEffect(() => {
    fetchLocation();
  }, [fetchLocation]);

  if (loading) {
    return <div className="p-8 text-center text-slate-500">Loading location environmental telemetry...</div>;
  }

  if (error || !data) {
    return (
      <div className="space-y-4">
        <Link
          to="/map"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
        >
          <ArrowLeft className="w-4 h-4" /> Back to Map
        </Link>
        <ErrorBanner
          message={error ?? 'Unable to load telemetry for this location.'}
          onRetry={fetchLocation}
        />
      </div>
    );
  }

  const rec = data.currentRecord;
  const historyItems = (data.history || []).filter((h) => h.recordedAt !== null);
  const lastHistory = historyItems[historyItems.length - 1];

  const shouldAppendCurrent =
    rec.recordedAt !== null &&
    rec.temperatureCelsius != null &&
    (!lastHistory?.recordedAt || new Date(rec.recordedAt) > new Date(lastHistory.recordedAt));

  const chartData = [
    ...historyItems.map((h) => ({
      time: formatShortTime(h.recordedAt!),
      temp: h.temperatureCelsius,
      rainfall: h.rainfallMmPerHour,
    })),
    ...(shouldAppendCurrent
      ? [
          {
            time: formatShortTime(rec.recordedAt!),
            temp: rec.temperatureCelsius,
            rainfall: rec.rainfallMmPerHour,
          },
        ]
      : []),
  ];

  return (
    <div className="space-y-6">
      <Link
        to="/map"
        className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
      >
        <ArrowLeft className="w-4 h-4" /> Back to Map
      </Link>

      {/* Location Header Banner */}
      <div className="bg-white p-6 rounded-xl shadow-sm border border-slate-200 flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-3xl font-extrabold text-slate-900">{data.name.toUpperCase()}</h1>
            {latParam && (
              <span className="bg-slate-100 text-slate-600 text-xs px-2 py-0.5 rounded font-semibold uppercase">
                Explored Area
              </span>
            )}
          </div>
          <p className="text-sm text-slate-500">{data.district} • Sri Lanka</p>
        </div>

        <div className="flex flex-col items-start sm:items-end gap-1.5">
          <div className="flex items-center gap-2.5">
            <span className="text-xs text-slate-500">Overall Risk:</span>
            <RiskBadge level={rec.overallRisk} />
          </div>
          <p className="text-xs text-slate-500">
            {rec.recordedAt ? (
              <>
                Last updated: {formatShortTime(rec.recordedAt)} (
                {formatRelativeTime(rec.recordedAt)})
              </>
            ) : (
              'Environmental data currently unavailable'
            )}

            {!latParam && rec.recordedAt && ' · Updates when the page is refreshed'}
          </p>
        </div>
      </div>

      {/* Metric Cards Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white p-5 rounded-xl border border-slate-200 space-y-2">
          <div className="flex justify-between items-center">
            <span className="text-xs font-bold text-slate-500 uppercase flex items-center gap-1">
              <Thermometer className="w-4 h-4 text-red-500" /> Temperature & Heat Risk
            </span>
            <RiskBadge level={rec.heatRisk} />
          </div>
          <p className="text-2xl font-black text-slate-900">
            {rec.temperatureCelsius != null
              ? `${rec.temperatureCelsius}°C`
              : 'Unavailable'}
          </p>

          <p className="text-xs text-slate-500">
            Humidity:{' '}
            {rec.humidityPercentage != null
              ? `${rec.humidityPercentage}%`
              : 'Unavailable'}
          </p>
        </div>

        <div className="bg-white p-5 rounded-xl border border-slate-200 space-y-2">
          <div className="flex justify-between items-center">
            <span className="text-xs font-bold text-slate-500 uppercase flex items-center gap-1">
              <Droplets className="w-4 h-4 text-blue-500" /> Air Quality
            </span>
            <RiskBadge level={rec.airQualityRisk} />
          </div>
          <p className="text-2xl font-black text-slate-900">AQI {rec.aqiValue ?? 'N/A'}</p>
        </div>

        <div className="bg-white p-5 rounded-xl border border-slate-200 space-y-2">
          <div className="flex justify-between items-center">
            <span className="text-xs font-bold text-slate-500 uppercase flex items-center gap-1">
              <CloudRain className="w-4 h-4 text-indigo-500" /> Rainfall
            </span>
          </div>
          <p className="text-2xl font-black text-slate-900">
            {rec.rainfallMmPerHour != null
              ? `${rec.rainfallMmPerHour} mm/hr`
              : 'Unavailable'}
          </p>
        </div>
      </div>

      {/* AI Safety Advisory Card */}
      <AiAdvisoryCard location={data} />

      {/* Historical Trend Chart */}
      <div className="bg-white p-6 rounded-xl border border-slate-200 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-bold text-slate-800 text-lg">24-Hour Temperature Trend</h2>
          <span className="text-xs font-medium text-slate-500">
            {chartData.length} snapshot{chartData.length === 1 ? '' : 's'} recorded
          </span>
        </div>

        {chartData.length < 2 ? (
            <div className="h-56 w-full rounded-xl bg-slate-50 border border-dashed border-slate-300 flex flex-col items-center justify-center text-center px-6">
              <p className="text-sm font-semibold text-slate-700">
                {latParam ? 'Live on-demand snapshot' : 'Building 24-hour trend'}
              </p>
              <p className="text-xs text-slate-500 mt-1 max-w-md">
                {chartData.length === 1
                  ? `Latest reading: ${chartData[0].temp ?? '--'}°C at ${chartData[0].time}. ${
                      latParam
                        ? 'Historical 24-hour trends are only recorded for the 10 primary monitored hubs.'
                        : 'Check back as 15-minute snapshots accumulate to view the full trend line.'
                    }`
                  : 'Waiting for initial telemetry snapshots to accumulate.'}
              </p>
            </div>
          ) : (
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="time" stroke="#64748b" fontSize={12} padding={{ left: 12, right: 12 }}/>
                <YAxis stroke="#64748b" fontSize={12} domain={['dataMin - 2', 'dataMax + 2']} />
                <Tooltip />
                <Line type="monotone" dataKey="temp" stroke="#ef4444" strokeWidth={3} dot={{ r: 4 }} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>
    </div>
  );
};