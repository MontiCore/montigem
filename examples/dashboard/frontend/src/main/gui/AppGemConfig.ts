/* (c) https://github.com/MontiCore/monticore */
import { provideAppInitializer } from '@angular/core';
import { config as baseConfig } from 'AppGemConfigTOP';
import { installDashboardPieChartInterpreter } from './DashboardPieChartInterpreter';

export const config = {
  ...baseConfig,
  providers: [...baseConfig.providers, provideAppInitializer(installDashboardPieChartInterpreter)],
};
