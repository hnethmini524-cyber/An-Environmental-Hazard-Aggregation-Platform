import axios from 'axios';
import type { LocationOverview, LocationDetail, AlertItem } from '../types';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';

const http = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
});

http.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 429) {
      const retryAfter = error.response.headers?.['retry-after'] ?? '60';
      return Promise.reject(
        new Error(`Too many requests — please wait ${retryAfter} seconds and try again.`)
      );
    }
    if (error.response?.status === 400 && error.response.data?.message) {
      return Promise.reject(new Error(error.response.data.message));
    }
    return Promise.reject(error);
  }
);

export const apiClient = {
  getLocations: async (): Promise<LocationOverview[]> => {
    const response = await http.get('/locations');
    return response.data;
  },

  getLocationDetails: async (name: string): Promise<LocationDetail> => {
    const response = await http.get(`/locations/${encodeURIComponent(name.trim())}`);
    return response.data;
  },

  exploreLocation: async (name: string, latitude: number, longitude: number): Promise<LocationDetail> => {
    const response = await http.get('/locations/explore', {
      params: { name: name.trim(), latitude, longitude },
    });
    return response.data;
  },

  getAlerts: async (): Promise<AlertItem[]> => {
    const response = await http.get('/alerts');
    return response.data;
  },

  subscribeToLiveAlerts: (onAlertReceived: (alert: AlertItem) => void): EventSource => {
    const eventSource = new EventSource(`${API_BASE_URL}/alerts/stream`);

    eventSource.addEventListener('HAZARD_ALERT', (event: MessageEvent) => {
      try {
        const data: AlertItem = JSON.parse(event.data);
        onAlertReceived(data);
      } catch (err) {
        console.error('Error parsing live SSE alert:', err);
      }
    });

    return eventSource;
  },
};