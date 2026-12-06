variable "image" {
  description = "The public Notes API image pinned to a full Git commit SHA."
  type        = string
  # Lowercase owner and repository. Never :latest.
  default = "ghcr.io/zhaiykyelubay/notes-api:7303a068b2acb8aeb38e68040d7ece37860ea48d"
}

variable "internal_port" {
  description = "The port my service listens on inside the container - the contract's PORT"
  type        = number
  default     = 8080
}

variable "host_port" {
  description = "The port on my laptop: http://localhost:<host_port>/healthz"
  type        = number
  default     = 8080
}

variable "restart_policy" {
  description = "What Docker does when my service exits: no, on-failure, always or unless-stopped"
  type        = string
  default     = "no"
}
