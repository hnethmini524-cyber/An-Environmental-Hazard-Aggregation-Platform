export type RiskLevel = 'UNKNOWN' | 'LOW' | 'MODERATE' | 'HIGH' | 'CRITICAL';
export type HazardType = 'HEAT' | 'AIR_QUALITY' | 'FLOOD' | 'RAINFALL' | 'OVERALL';

export interface LocationOverview {
  id: number;
  name: string;
  district: string;
  latitude: number;
  longitude: number;
  overallRisk: RiskLevel;
  heatRisk: RiskLevel;
  airQualityRisk: RiskLevel;
  floodRisk: RiskLevel;
  updatedAt: string | null;
}

export interface EnvironmentalRecord {
  temperatureCelsius: number | null;
  humidityPercentage: number | null;
  aqiValue: number | null;
  rainfallMmPerHour: number | null;
  riverLevelMeters: number | null;
  heatRisk: RiskLevel;
  airQualityRisk: RiskLevel;
  floodRisk: RiskLevel;
  overallRisk: RiskLevel;
  recordedAt: string | null;
}

export interface LocationDetail {
  id: number;
  name: string;
  district: string;
  latitude: number;
  longitude: number;
  currentRecord: EnvironmentalRecord;
  history: EnvironmentalRecord[];
  aiAdvisory?: SafetyAdvisory;
}

export interface AlertItem {
  id: number;
  locationName: string;
  hazardType: HazardType;
  severity: RiskLevel;
  message: string;
  createdAt: string;
}

export interface SafetyAdvisory {
  locationName: string;
  summaryHeadline: string;
  keyActionSteps: string[];
}

