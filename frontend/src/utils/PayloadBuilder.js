/**
 * Chainable builder for API request payloads.
 * Usage: new PayloadBuilder().set("email", email).set("password", pwd).build()
 */
export class PayloadBuilder {
  constructor() {
    this._payload = {}
  }

  set(key, value) {
    this._payload[key] = value
    return this
  }

  build() {
    return { ...this._payload }
  }
}
