export interface ReadingProgressHeartbeatRequest {
  secondsDelta: number;
  positionPercent: number;
}

export interface ReadingProgressResponse {
  articleId: number;
  secondsSpent: number;
  lastPositionPercent: number;
  completed: boolean;
}
