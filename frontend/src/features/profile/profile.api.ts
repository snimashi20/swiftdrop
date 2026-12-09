import { api } from "../../lib/api";

export interface UserProfile {
  id: number;
  email: string;
  fullName: string;
  phoneNumber?: string;
  provider: string;
  role: string;
  enabled?: boolean;
  status?: string;
}

export interface UpdateProfileRequest {
  fullName: string;
  phoneNumber?: string;
}

export interface Address {
  id: number;
  addressLabel?: string;
  label?: string;
  recipientName?: string;
  phoneNumber?: string;
  streetAddress: string;
  city: string;
  district: string;
  postalCode?: string;
  isDefault?: boolean;
}

export interface CreateAddressRequest {
  addressLabel: string;
  streetAddress: string;
  city: string;
  district: string;
  postalCode?: string;
  isDefault?: boolean;
}

export const fetchUserProfile = async (): Promise<UserProfile> => {
  const response = await api.get<UserProfile>("/users/me");
  return response.data;
};

export const updateUserProfile = async (data: UpdateProfileRequest): Promise<UserProfile> => {
  const response = await api.put<UserProfile>("/users/me", data);
  return response.data;
};

export const fetchUserAddresses = async (): Promise<Address[]> => {
  const response = await api.get<Address[]>("/users/addresses");
  return response.data;
};

export const createUserAddress = async (data: CreateAddressRequest): Promise<Address> => {
  const response = await api.post<Address>("/users/addresses", data);
  return response.data;
};

export const updateUserAddress = async (addressId: number, data: CreateAddressRequest): Promise<Address> => {
  const response = await api.put<Address>(`/users/addresses/${addressId}`, data);
  return response.data;
};

export const deleteUserAddress = async (addressId: number): Promise<void> => {
  await api.delete(`/users/addresses/${addressId}`);
};

export interface CourierFullProfile extends UserProfile {
  nicNumber?: string;
  dateOfBirth?: string;
  residentialAddress?: string;
  vehicleType?: string;
  vehiclePlateNumber?: string;
  vehicleModel?: string | null;
  vehicleColor?: string | null;
  profilePhotoUrl?: string | null;
  drivingLicenseNumber?: string;
  drivingLicenseExpiry?: string;
  zoneId?: number;
  zoneName?: string;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  nicFrontPhotoUrl?: string;
  nicBackPhotoUrl?: string;
}

export const fetchCourierProfile = async (): Promise<CourierFullProfile> => {
  const response = await api.get<CourierFullProfile>("/courier/profile");
  return response.data;
};

/** What customers see about the courier on the tracking page. */
export interface CourierPublicProfile {
  profilePhotoUrl: string | null;
  vehicleModel: string | null;
  vehicleColor: string | null;
}

export const uploadCourierPhoto = async (file: File): Promise<CourierPublicProfile> => {
  const form = new FormData();
  form.append("file", file);
  const response = await api.post<CourierPublicProfile>("/courier/profile/photo", form, {
    headers: { "Content-Type": "multipart/form-data" },
  });
  return response.data;
};

export const removeCourierPhoto = async (): Promise<CourierPublicProfile> => {
  const response = await api.delete<CourierPublicProfile>("/courier/profile/photo");
  return response.data;
};

export const updateCourierVehicle = async (data: {
  vehicleModel: string;
  vehicleColor: string;
}): Promise<CourierPublicProfile> => {
  const response = await api.put<CourierPublicProfile>("/courier/profile/vehicle", data);
  return response.data;
};
