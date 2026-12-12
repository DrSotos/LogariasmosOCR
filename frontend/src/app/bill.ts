// Even the two numeric-looking fields are strings to retain leading zeroes.
export interface Bill {
  full_name: string;
  street_address: string;
  postal_code: string;
  city_or_area: string;
  supply_number: string;
}

export type Extraction = { [K in keyof Bill]: string | null };
