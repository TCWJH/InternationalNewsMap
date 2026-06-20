import { useQuery } from '@tanstack/react-query';
import { countryApi } from '@/api/country';

export function useCountries() {
  return useQuery({
    queryKey: ['countries', 'all'],
    queryFn: async () => {
      const res = await countryApi.getAll();
      return res.data;
    },
    staleTime: 30 * 60 * 1000,
  });
}

export function useCountry(code: string | null) {
  return useQuery({
    queryKey: ['countries', code],
    queryFn: async () => {
      if (!code) return null;
      const res = await countryApi.get(code);
      return res.data;
    },
    enabled: !!code,
    staleTime: 30 * 60 * 1000,
  });
}

export function useContinents() {
  return useQuery({
    queryKey: ['countries', 'continents'],
    queryFn: async () => {
      const res = await countryApi.getContinents();
      return res.data;
    },
    staleTime: 60 * 60 * 1000,
  });
}

export function useRiskMap() {
  return useQuery({
    queryKey: ['countries', 'risk-map'],
    queryFn: async () => {
      const res = await countryApi.getRiskMap();
      return res.data;
    },
    staleTime: 5 * 60 * 1000,
  });
}

export function useLayers() {
  return useQuery({
    queryKey: ['countries', 'layers'],
    queryFn: async () => {
      const res = await countryApi.getLayers();
      return res.data;
    },
    staleTime: 30 * 60 * 1000,
  });
}
