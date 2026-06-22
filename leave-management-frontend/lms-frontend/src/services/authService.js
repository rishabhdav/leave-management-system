import axiosInstance from '../api/axiosInstance';

export async function login(email, password) {
  const { data } = await axiosInstance.post('/auth/login', { email, password });
  return data; // { accessToken, refreshToken, tokenType, expiresIn, name, email, role }
}

export async function refreshTokens(refreshToken) {
  const { data } = await axiosInstance.post('/auth/refresh', { refreshToken });
  return data;
}

export async function logout(refreshToken) {
  await axiosInstance.post('/auth/logout', { refreshToken });
}
