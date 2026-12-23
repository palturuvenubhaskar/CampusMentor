export function validateNewPassword(newPassword: string, confirmPassword: string): {
  newPassword?: string
  confirmPassword?: string
} {
  const errors: { newPassword?: string; confirmPassword?: string } = {}
  if (newPassword.length < 10 || newPassword.length > 100) {
    errors.newPassword = 'Use 10 to 100 characters.'
  } else if (!/[A-Za-z]/.test(newPassword) || !/[0-9]/.test(newPassword)) {
    errors.newPassword = 'Include at least one letter and one digit.'
  }
  if (confirmPassword !== newPassword) {
    errors.confirmPassword = 'Passwords do not match.'
  }
  return errors
}
