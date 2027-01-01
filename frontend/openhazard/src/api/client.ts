import axios from 'axios';
import type { LocationOverview, LocationDetail, AlertItem } from '../types';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';

const http = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
});

// Stores GET requests that are currently in progress.
const inFlightRequests = new Map<string, Promise<unknown>>();

function getDeduplicated<T>(
  key: string,
  request: () => Promise<T>
): Promise<T> {
  const existingRequest = inFlightRequests.get(key);

  if (existingRequest) {
    return existingRequest as Promise<T>;
  }

  const newRequest = request();

  inFlightRequests.set(key, newRequest);

  // Remove the request after either success or failure.
  const cleanup = () => {
    if (inFlightRequests.get(key) === newRequest) {
      inFlightRequests.delete(key);
    }
  };

  newRequest.then(cleanup, cleanup);

  return newRequest;
}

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
  getLocations: (): Promise<LocationOverview[]> =>
    getDeduplicated('GET:/locations', async () => {
      const response = await http.get<LocationOverview[]>('/locations');
      return response.data;
    }),

  getLocationDetails: (name: string): Promise<LocationDetail> => {
    const normalizedName = name.trim();
    const key = `GET:/locations/${encodeURIComponent(normalizedName)}`;

    return getDeduplicated(key, async () => {
      const response = await http.get<LocationDetail>(
        `/locations/${encodeURIComponent(normalizedName)}`
      );

      return response.data;
    });
  },

  exploreLocation: (
    name: string,
    latitude: number,
    longitude: number
  ): Promise<LocationDetail> => {
    const normalizedName = name.trim();
    const key = `GET:/locations/explore:${normalizedName}:${latitude}:${longitude}`;

    return getDeduplicated(key, async () => {
      const response = await http.get<LocationDetail>('/locations/explore', {
        params: {
          name: normalizedName,
          latitude,
          longitude,
        },
      });

      return response.data;
    });
  },

  getAlerts: (): Promise<AlertItem[]> =>
    getDeduplicated('GET:/alerts', async () => {
      const response = await http.get<AlertItem[]>('/alerts');
      return response.data;
    }),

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