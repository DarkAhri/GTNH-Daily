package dev.ahri.gtnhdaily;

import android.content.*;

public class ClockReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context c, Intent intent) {
    DailyJob.reset(c);
  }
}
