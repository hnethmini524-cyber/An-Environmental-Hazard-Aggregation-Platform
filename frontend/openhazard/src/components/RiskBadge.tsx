import React from 'react';
import type { RiskLevel } from '../types';

interface Props {
  level: RiskLevel;
}

export const RiskBadge: React.FC<Props> = ({ level }) => {
  const styles: Record<RiskLevel, string> = {
    UNKNOWN: 'bg-slate-100 text-slate-600 border-slate-300',
    LOW: 'bg-green-100 text-green-800 border-green-300',
    MODERATE: 'bg-yellow-100 text-yellow-800 border-yellow-300',
    HIGH: 'bg-red-100 text-red-800 border-red-300',
    CRITICAL: 'bg-rose-100 text-rose-800 border-rose-300',
  };
  
  const labels: Record<RiskLevel, string> = {
    UNKNOWN: 'UNKNOWN',
    LOW: 'LOW',
    MODERATE: 'MODERATE',
    HIGH: 'HIGH',
    CRITICAL: 'CRITICAL',
  };

  return (
    <span
      className={`px-2.5 py-0.5 text-xs font-semibold rounded-full border ${
        styles[level]
      }`}
    >
      {labels[level]}
    </span>
  );
};