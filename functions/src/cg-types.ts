// Only the Coingecko fields Tail reads (docs.coingecko.com, checked 2026-12-09). Everything optional: never trust upstream shape.

export interface CgInfoResponse {
  data?: {
    attributes?: {
      address?: string;
      name?: string;
      symbol?: string;
      image_url?: string | null;
      image?: { large?: string; small?: string; thumb?: string };
      gt_score?: number;
      gt_verified?: boolean;
      coingecko_coin_id?: string | null;
      is_nsfw?: boolean;
      holders?: { count?: number; distribution_percentage?: Record<string, string> };
      mint_authority?: string | null;
      freeze_authority?: string | null;
      is_honeypot?: boolean | string;
      developer_holding_percentage?: string | null;
      launchpad_details?: { graduation_percentage?: number; completed?: boolean };
    };
  };
}

export interface CgPoolsResponse {
  data?: {
    attributes?: {
      address?: string;
      name?: string;
      pool_created_at?: string;
      reserve_in_usd?: string | null;
      token_price_usd?: string;
      price_change_percentage?: Record<string, string>;
      transactions?: Record<string, { buys?: number; sells?: number }>;
      volume_usd?: Record<string, string>;
    };
  }[];
}

export interface CgPriceResponse {
  data?: {
    attributes?: {
      token_prices?: Record<string, string>;
      h24_price_change_percentage?: Record<string, string>;
      total_reserve_in_usd?: Record<string, string>;
    };
  };
}

export interface CgTopHoldersResponse {
  data?: {
    attributes?: {
      last_updated_at?: string;
      holders?: {
        rank?: number;
        address?: string;
        label?: string | null;
        amount?: string;
        percentage?: string;
        value?: string;
        explorer_url?: string;
      }[];
    };
  };
}

export interface CgBalancesResponse {
  data?: {
    attributes?: {
      total_value_usd?: string;
      total_holdings?: number; // rows behind the filters (value_usd_min etc.), across all pages
      balances?: {
        address?: string;
        token_type?: string;
        name?: string;
        symbol?: string;
        decimals?: number;
        balance?: string | null;
        balance_raw?: string;
        price_usd?: string | null;
        value_usd?: string | null;
      }[];
    };
  };
}

export interface CgPnlResponse {
  data?: {
    attributes?: {
      total_realized_pnl_usd?: string;
      total_unrealized_pnl_usd?: string;
      token_stats?: {
        address?: string;
        realized_pnl_usd?: string;
        unrealized_pnl_usd?: string | null;
        average_buy_price_usd?: string;
      }[];
    };
  };
}

export interface CgRwaMarket {
  id?: string;
  symbol?: string;
  name?: string;
  asset_type?: string;
  image?: string;
  tokenized_market_data?: {
    current_price?: number | null;
    market_cap?: number | null;
    total_volume?: number | null;
    high_24h?: number | null;
    low_24h?: number | null;
    price_change_percentage_24h?: number | null;
    price_change_percentage_7d_in_currency?: number | null;
    sparkline_in_7d?: { price?: number[] };
  };
}
export type CgRwaMarketsResponse = CgRwaMarket[] | { items?: CgRwaMarket[]; data?: CgRwaMarket[] };

export interface CgRwaDetail {
  id?: string;
  name?: string;
  symbol?: string;
  asset_type?: string;
  tokens?: {
    id?: string;
    symbol?: string;
    name?: string;
    platforms?: Record<string, string>;
    issuer_details?: { id?: string; name?: string };
  }[];
}

export interface CgRwaChart {
  tokenized_prices?: [number, number][];
  tokenized_market_caps?: [number, number][];
  tokenized_total_volumes?: [number, number][];
}
